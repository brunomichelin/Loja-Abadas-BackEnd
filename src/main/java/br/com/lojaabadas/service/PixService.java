package br.com.lojaabadas.service;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.EventoWebhook;
import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.model.Enums.StatusPix;
import br.com.lojaabadas.model.Enums.TipoParcela;
import br.com.lojaabadas.model.PagamentoPix;
import br.com.lojaabadas.model.Pedido;
import br.com.lojaabadas.pix.PixGateway;
import br.com.lojaabadas.pix.ChavePixGateway;
import br.com.lojaabadas.repo.Repos.EventoWebhookRepo;
import br.com.lojaabadas.repo.Repos.PagamentoPixRepo;
import br.com.lojaabadas.repo.Repos.PedidoRepo;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PixService {

    private static final Logger log = LoggerFactory.getLogger(PixService.class);

    private final PedidoRepo pedidos;
    private final PagamentoPixRepo pagamentos;
    private final EventoWebhookRepo eventos;
    private final PedidoService pedidoService;
    private final PixGateway gateway;
    private final AppProperties props;

    /** RF50/RF59: gera a cobrança PIX do pedido, ou devolve a que ainda está válida. */
    @Transactional
    public PixDto gerar(UsuarioLogado u, Long pedidoId) {
        Pedido p = doDono(u, pedidoId);
        boolean entrada = p.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO || p.getStatus() == StatusPedido.EXPIRADO;
        boolean saldo = p.getStatus() == StatusPedido.AGUARDANDO_SALDO;
        if (!entrada && !saldo) {
            throw ApiException.conflito("Este pedido não aceita mais pagamento");
        }
        TipoParcela parcela = entrada ? TipoParcela.ENTRADA : TipoParcela.SALDO;
        BigDecimal valor = entrada ? PedidoService.valorEntrada(p.getTotal()) : pedidoService.saldoDevedor(p);
        if (valor.signum() <= 0) throw ApiException.conflito("Este pedido não possui saldo pendente");

        LocalDateTime agora = LocalDateTime.now();
        List<PagamentoPix> existentes = pagamentos.findByPedidoIdOrderByIdDesc(pedidoId);
        Optional<PagamentoPix> valido = existentes.stream()
                .filter(x -> x.getStatus() == StatusPix.PENDENTE
                        && (gateway instanceof ChavePixGateway || x.getExpiraEm().isAfter(agora))
                        && x.getValor().compareTo(valor) == 0
                        && (x.getParcela() == null || x.getParcela() == parcela)
                        && (!(gateway instanceof ChavePixGateway chave)
                        || chave.payloadAtual(x.getQrPayload(), x.getTxid(), x.getValor())))
                .findFirst();
        if (valido.isPresent()) {
            return dto(valido.get());
        }
        existentes.stream().filter(x -> x.getStatus() == StatusPix.PENDENTE).forEach(x -> x.setStatus(StatusPix.EXPIRADO));
        if (p.getStatus() == StatusPedido.EXPIRADO) {
            pedidoService.mudarStatus(p, StatusPedido.AGUARDANDO_PAGAMENTO, u.email(), "Novo PIX gerado");
        }
        int validade = props.getPix().getValidadeMinutos();
        String txid = ("LJ" + UUID.randomUUID().toString().replace("-", "")).substring(0, 32);
        String descricao = entrada ? "Entrada 50% do pedido " : "Saldo final do pedido ";
        PixGateway.PixCobranca cob = gateway.criar(txid, valor, validade * 60, descricao + p.getNumero());
        PagamentoPix pg = new PagamentoPix();
        pg.setPedido(p);
        pg.setTxid(txid);
        pg.setValor(valor);
        pg.setParcela(parcela);
        pg.setQrPayload(cob.qrPayload());
        pg.setExpiraEm(agora.plusMinutes(validade));
        pagamentos.save(pg);
        return dto(pg);
    }

    /**
     * RF53: aviso de pagamento do PSP. Idempotente pelo endToEndId (RF: o mesmo webhook duas vezes
     * não gera dois pagamentos). Divergências ficam registradas para o lojista tratar (RF56).
     */
    @Transactional
    public String processar(WebhookPixReq req, String payloadBruto) {
        String e2e = req.endToEndId();
        if (e2e != null && eventos.existsByEndToEndId(e2e)) {
            return "JA_PROCESSADO";
        }
        String resultado;
        Optional<PagamentoPix> opt = pagamentos.findByTxid(req.txid());
        if (opt.isEmpty()) {
            resultado = "TXID_DESCONHECIDO";
        } else {
            PagamentoPix pg = opt.get();
            Pedido p = pg.getPedido();
            if (pg.getStatus() == StatusPix.PAGO || pg.getStatus() == StatusPix.ESTORNADO) {
                resultado = "DUPLICADO";
            } else if (req.valor().compareTo(pg.getValor()) != 0) {
                resultado = "DIVERGENTE_VALOR";
            } else if (p.getStatus() == StatusPedido.CANCELADO) {
                resultado = "PEDIDO_CANCELADO";
            } else if (!parcelaAceita(pg, p)) {
                resultado = "PARCELA_FORA_DA_ETAPA";
            } else {
                pg.setStatus(StatusPix.PAGO);
                pg.setPagoEm(LocalDateTime.now());
                pg.setIdPsp(e2e);
                pedidoService.expirarCobrancasPendentes(p);
                if (p.getStatus() == StatusPedido.AGUARDANDO_SALDO) {
                    pedidoService.confirmarSaldo(p);
                } else {
                    pedidoService.confirmarPagamento(p);
                }
                resultado = "PROCESSADO";
            }
        }
        EventoWebhook ev = new EventoWebhook();
        ev.setEndToEndId(e2e);
        ev.setTxid(req.txid());
        ev.setPayload(payloadBruto == null ? null : (payloadBruto.length() > 3900 ? payloadBruto.substring(0, 3900) : payloadBruto));
        ev.setResultado(resultado);
        eventos.save(ev);
        if (!"PROCESSADO".equals(resultado)) {
            log.warn("Webhook PIX com resultado {} (txid {})", resultado, req.txid());
        }
        return resultado;
    }

    /** RF55: rotina que reconcilia cobranças pendentes e expira as vencidas. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void reconciliarPendentes() {
        LocalDateTime agora = LocalDateTime.now();
        for (PagamentoPix pg : pagamentos.findByStatus(StatusPix.PENDENTE)) {
            if (gateway instanceof ChavePixGateway) continue;
            boolean pago = consultarEProcessar(pg);
            if (!pago && pg.getStatus() == StatusPix.PENDENTE && pg.getExpiraEm().isBefore(agora)) {
                pg.setStatus(StatusPix.EXPIRADO);
                Pedido p = pg.getPedido();
                if (p.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO) {
                    pedidoService.mudarStatus(p, StatusPedido.EXPIRADO, "sistema", "PIX expirado sem pagamento");
                }
            }
        }
    }

    /** Botão "Já paguei": consulta o PSP agora, sem esperar o webhook. */
    @Transactional
    public StatusPedidoDto verificar(UsuarioLogado u, Long pedidoId) {
        Pedido p = doDono(u, pedidoId);
        pagamentos.findByPedidoIdOrderByIdDesc(pedidoId).stream()
                .filter(x -> x.getStatus() == StatusPix.PENDENTE).findFirst().ifPresent(this::consultarEProcessar);
        StatusPix px = pagamentos.findByPedidoIdOrderByIdDesc(pedidoId).stream().findFirst().map(PagamentoPix::getStatus).orElse(null);
        return new StatusPedidoDto(p.getStatus(), px);
    }

    /** Confirmação administrativa após conferir o crédito no extrato bancário. */
    @Transactional
    public void confirmarPagamentoManual(Long pedidoId, UsuarioLogado admin) {
        PagamentoPix pg = pagamentos.findByPedidoIdOrderByIdDesc(pedidoId).stream()
                .filter(x -> x.getStatus() == StatusPix.PENDENTE)
                .findFirst()
                .orElseThrow(() -> ApiException.conflito("Não há PIX pendente para confirmar"));
        String endToEndId = "MANUAL-" + UUID.randomUUID();
        String resultado = processar(new WebhookPixReq(pg.getTxid(), pg.getValor(), endToEndId),
                "Confirmado manualmente por " + admin.email());
        if (!"PROCESSADO".equals(resultado)) {
            throw ApiException.conflito("O PIX não pôde ser confirmado: " + resultado);
        }
    }

    private boolean consultarEProcessar(PagamentoPix pg) {
        try {
            Optional<PixGateway.PixConfirmacao> c = gateway.consultar(pg.getTxid());
            if (c.isPresent()) {
                processar(new WebhookPixReq(pg.getTxid(), c.get().valor(), c.get().endToEndId()), "reconciliacao");
                return pg.getStatus() == StatusPix.PAGO;
            }
        } catch (Exception e) {
            log.warn("Falha ao consultar PIX {}: {}", pg.getTxid(), e.getMessage());
        }
        return false;
    }

    private Pedido doDono(UsuarioLogado u, Long pedidoId) {
        return pedidos.findById(pedidoId).filter(p -> p.getUsuario().getId().equals(u.id()))
                .orElseThrow(() -> ApiException.naoEncontrado("Pedido não encontrado"));
    }

    private PixDto dto(PagamentoPix g) {
        return new PixDto(g.getTxid(), g.getValor(), g.getQrPayload(), g.getExpiraEm(), g.getStatus());
    }

    private boolean parcelaAceita(PagamentoPix pagamento, Pedido pedido) {
        if (pedido.getStatus() == StatusPedido.AGUARDANDO_SALDO) {
            return pagamento.getParcela() == TipoParcela.SALDO;
        }
        if (pedido.getStatus() == StatusPedido.AGUARDANDO_PAGAMENTO || pedido.getStatus() == StatusPedido.EXPIRADO) {
            return pagamento.getParcela() == null || pagamento.getParcela() == TipoParcela.ENTRADA;
        }
        return false;
    }
}
