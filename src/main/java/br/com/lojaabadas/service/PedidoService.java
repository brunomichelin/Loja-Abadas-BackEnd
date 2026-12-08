package br.com.lojaabadas.service;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.*;
import br.com.lojaabadas.model.Enums.StatusArte;
import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.model.Enums.StatusPix;
import br.com.lojaabadas.model.Enums.TipoEntrega;
import br.com.lojaabadas.repo.Repos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PedidoService {

    private final PedidoRepo pedidos;
    private final CarrinhoItemRepo carrinho;
    private final ItemPedidoRepo itens;
    private final ArteRepo artes;
    private final PagamentoPixRepo pagamentos;
    private final EventoWebhookRepo eventos;
    private final UsuarioRepo usuarios;
    private final ArteService arteService;
    private final NotificacaoService notificacao;
    private final EstornoPixService estornoPix;

    // ================= Cliente =================

    @Transactional
    public PedidoDto criar(UsuarioLogado u, PedidoReq r) {
        List<CarrinhoItem> cart = carrinho.findByUsuarioIdOrderByIdAsc(u.id());
        if (cart.isEmpty()) {
            throw ApiException.invalida("Seu carrinho está vazio");
        }
        if (r.tipoEntrega() == TipoEntrega.ENTREGA && (r.enderecoEntrega() == null || r.enderecoEntrega().isBlank())) {
            throw ApiException.invalida("Informe o endereço de entrega");
        }
        Pedido p = new Pedido();
        p.setNumero(UUID.randomUUID().toString()); // provisório; o número definitivo usa o id
        p.setUsuario(usuarios.getReferenceById(u.id()));
        p.setTipoEntrega(r.tipoEntrega());
        p.setEnderecoEntrega(r.tipoEntrega() == TipoEntrega.ENTREGA ? r.enderecoEntrega().trim() : null);

        BigDecimal total = BigDecimal.ZERO;
        for (CarrinhoItem c : cart) {
            Produto prod = c.getProduto();
            if (!prod.isAtivo() || !c.getVariacao().isAtiva()) {
                throw ApiException.invalida("Item indisponível: " + prod.getNome());
            }
            if (c.getQuantidade() < prod.getQtdMinima()) {
                throw ApiException.invalida("Quantidade mínima de " + prod.getNome() + ": " + prod.getQtdMinima());
            }
            if (prod.isPersonalizavel() && (c.getArte() == null || c.getArte().getConfirmadaEm() == null)) {
                throw ApiException.invalida("Confirme a arte de \"" + prod.getNome() + "\" antes de finalizar");
            }
            if (c.getArte() != null && !c.getArte().getLista().isEmpty()
                    && c.getArte().getLista().size() != c.getQuantidade()) {
                throw ApiException.invalida("A quantidade de \"" + prod.getNome() + "\" deve ser igual ao número de linhas da lista de nomes ("
                        + c.getArte().getLista().size() + "). Edite a arte ou a quantidade no carrinho.");
            }
            ItemPedido ip = new ItemPedido();
            ip.setPedido(p);
            ip.setProduto(prod);
            ip.setVariacao(c.getVariacao());
            ip.setQuantidade(c.getQuantidade());
            ip.setPrecoUnitario(CarrinhoService.precoUnitario(prod, c.getVariacao()));
            ip.setArte(c.getArte());
            p.getItens().add(ip);
            total = total.add(ip.getPrecoUnitario().multiply(BigDecimal.valueOf(ip.getQuantidade())));
        }
        p.setTotal(total);
        pedidos.save(p);
        p.setNumero(String.format("P%d-%06d", LocalDate.now().getYear(), p.getId()));
        registrar(p, null, StatusPedido.AGUARDANDO_PAGAMENTO, u.email(), "Pedido criado");
        carrinho.deleteByUsuarioId(u.id());
        return paraDto(p, false);
    }

    @Transactional(readOnly = true)
    public List<PedidoResumoDto> listar(UsuarioLogado u) {
        return pedidos.findByUsuarioIdOrderByCriadoEmDesc(u.id()).stream().map(this::resumo).toList();
    }

    @Transactional(readOnly = true)
    public PedidoDto obter(UsuarioLogado u, Long id) {
        return paraDto(carregar(u, id), u.admin());
    }

    @Transactional
    public PedidoDto cancelar(UsuarioLogado u, Long id) {
        Pedido p = carregar(u, id);
        if (p.getStatus() != StatusPedido.AGUARDANDO_PAGAMENTO && p.getStatus() != StatusPedido.EXPIRADO) {
            throw ApiException.conflito("O pedido não pode mais ser cancelado");
        }
        expirarCobrancasPendentes(p);
        mudarStatus(p, StatusPedido.CANCELADO, u.email(), "Cancelado pelo cliente");
        return paraDto(p, false);
    }

    @Transactional(readOnly = true)
    public StatusPedidoDto status(UsuarioLogado u, Long id) {
        Pedido p = carregar(u, id);
        StatusPix px = pagamentos.findByPedidoIdOrderByIdDesc(id).stream().findFirst().map(PagamentoPix::getStatus).orElse(null);
        return new StatusPedidoDto(p.getStatus(), px);
    }

    /** O cliente corrige a arte reprovada e a reenvia para nova análise. */
    @Transactional
    public PedidoDto reenviarArte(UsuarioLogado u, Long arteId) {
        Arte a = arteService.carregarDoDono(u, arteId);
        if (a.getStatus() != StatusArte.REPROVADA) {
            throw ApiException.conflito("Só é possível reenviar uma arte reprovada");
        }
        ItemPedido item = itens.findByArteId(arteId).stream().findFirst()
                .orElseThrow(() -> ApiException.invalida("Arte não vinculada a um pedido"));
        LocalDateTime agora = LocalDateTime.now();
        a.setVersao(a.getVersao() + 1); // nova versão da arte a cada reenvio
        a.setStatus(StatusArte.ENVIADA);
        a.setConfirmadaEm(agora);
        a.setCongeladaEm(agora);
        Pedido p = item.getPedido();
        boolean aindaReprovada = p.getItens().stream()
                .anyMatch(i -> i.getArte() != null && i.getArte().getStatus() == StatusArte.REPROVADA);
        if (!aindaReprovada && p.getStatus() == StatusPedido.ARTE_REPROVADA) {
            mudarStatus(p, StatusPedido.ARTE_EM_ANALISE, u.email(), "Arte reenviada pelo cliente");
        }
        return paraDto(p, false);
    }

    // ================= Chamado pelo módulo de pagamento =================

    /** Entrada PIX confirmada: congela a arte e segue para análise (ou produção se não houver arte). */
    public void confirmarPagamento(Pedido p) {
        mudarStatus(p, StatusPedido.PAGO, "sistema", "Entrada PIX de 50% confirmada");
        LocalDateTime agora = LocalDateTime.now();
        boolean temArte = false;
        for (ItemPedido i : p.getItens()) {
            if (i.getArte() != null) {
                temArte = true;
                i.getArte().setCongeladaEm(agora);
                if (i.getArte().getStatus() == StatusArte.RASCUNHO) {
                    i.getArte().setStatus(StatusArte.ENVIADA);
                }
            }
        }
        notificacao.enviar(p.getUsuario().getEmail(), "Pagamento confirmado - pedido " + p.getNumero(),
                "Recebemos a entrada de R$ " + valorEntrada(p.getTotal()) + ". O saldo será pago quando o produto estiver pronto.");
        if (temArte) {
            mudarStatus(p, StatusPedido.ARTE_EM_ANALISE, "sistema", "Arte aguardando análise do lojista");
        } else {
            iniciarProducao(p, "sistema");
        }
    }

    /** Saldo PIX confirmado: o pedido fica liberado para entrega ou retirada. */
    public void confirmarSaldo(Pedido p) {
        mudarStatus(p, StatusPedido.PRONTO, "sistema", "Saldo final PIX confirmado. Pedido totalmente pago e liberado para entrega ou retirada.");
    }

    public void expirarCobrancasPendentes(Pedido p) {
        for (PagamentoPix pg : pagamentos.findByPedidoIdOrderByIdDesc(p.getId())) {
            if (pg.getStatus() == StatusPix.PENDENTE) {
                pg.setStatus(StatusPix.EXPIRADO);
            }
        }
    }

    public void mudarStatus(Pedido p, StatusPedido para, String usuario, String obs) {
        StatusPedido de = p.getStatus();
        p.setStatus(para);
        registrar(p, de, para, usuario, obs);
        notificacao.enviar(p.getUsuario().getEmail(), "Pedido " + p.getNumero() + ": " + rotulo(para),
                obs == null ? "" : obs);
    }

    // ================= Administração =================

    @Transactional(readOnly = true)
    public PageDto<PedidoResumoDto> listarAdmin(StatusPedido status, String numero, int pagina) {
        PageRequest pr = PageRequest.of(Math.max(pagina, 0), 20);
        Page<Pedido> page;
        if (numero != null && !numero.isBlank()) {
            page = pedidos.findByNumeroContainingIgnoreCaseOrderByCriadoEmDesc(numero.trim(), pr);
        } else if (status != null) {
            page = pedidos.findByStatusOrderByCriadoEmDesc(status, pr);
        } else {
            page = pedidos.findAllByOrderByCriadoEmDesc(pr);
        }
        return new PageDto<>(page.getContent().stream().map(this::resumo).toList(), page.getNumber(),
                page.getTotalPages(), page.getTotalElements());
    }

    @Transactional
    public PedidoDto alterarStatus(Long id, StatusReq r, UsuarioLogado admin) {
        Pedido p = pedidos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Pedido não encontrado"));
        if (!RegrasStatus.permitidoManual(p.getStatus(), r.status())) {
            throw ApiException.conflito("Transição não permitida: " + p.getStatus() + " -> " + r.status());
        }
        if (r.codigoRastreio() != null && !r.codigoRastreio().isBlank()) {
            p.setCodigoRastreio(r.codigoRastreio().trim());
        }
        if (r.status() == StatusPedido.CANCELADO) {
            expirarCobrancasPendentes(p);
        }
        StatusPedido destino = r.status();
        String observacao = r.observacao();
        BigDecimal saldo = destino == StatusPedido.PRONTO ? saldoDevedor(p) : BigDecimal.ZERO;
        if (saldo.signum() > 0) {
            destino = StatusPedido.AGUARDANDO_SALDO;
            observacao = "Produto pronto. Pague o saldo de R$ " + saldo
                    + " via PIX para liberar a entrega ou retirada.";
        }
        mudarStatus(p, destino, admin.email(), observacao);
        return paraDto(p, true);
    }

    @Transactional
    public PedidoDto aprovarArte(Long arteId, UsuarioLogado admin) {
        Arte a = artes.findById(arteId).orElseThrow(() -> ApiException.naoEncontrado("Arte não encontrada"));
        Pedido p = pedidoDaArte(arteId);
        if (p.getStatus() != StatusPedido.ARTE_EM_ANALISE && p.getStatus() != StatusPedido.ARTE_REPROVADA) {
            throw ApiException.conflito("O pedido não está em análise de arte");
        }
        if (a.getStatus() != StatusArte.ENVIADA) {
            throw ApiException.conflito("Esta arte não está aguardando análise");
        }
        a.setStatus(StatusArte.APROVADA);
        a.setMotivoReprovacao(null);
        boolean todas = p.getItens().stream().filter(i -> i.getArte() != null)
                .allMatch(i -> i.getArte().getStatus() == StatusArte.APROVADA);
        if (todas) {
            iniciarProducao(p, admin.email());
        }
        return paraDto(p, true);
    }

    @Transactional
    public PedidoDto reprovarArte(Long arteId, String motivo, UsuarioLogado admin) {
        Arte a = artes.findById(arteId).orElseThrow(() -> ApiException.naoEncontrado("Arte não encontrada"));
        Pedido p = pedidoDaArte(arteId);
        if (p.getStatus() != StatusPedido.ARTE_EM_ANALISE && p.getStatus() != StatusPedido.ARTE_REPROVADA) {
            throw ApiException.conflito("O pedido não está em análise de arte");
        }
        if (a.getStatus() != StatusArte.ENVIADA) {
            throw ApiException.conflito("Esta arte não está aguardando análise");
        }
        a.setStatus(StatusArte.REPROVADA);
        a.setMotivoReprovacao(motivo.trim());
        a.setCongeladaEm(null); // o cliente pode editar de novo
        a.setConfirmadaEm(null);
        if (p.getStatus() == StatusPedido.ARTE_EM_ANALISE) {
            mudarStatus(p, StatusPedido.ARTE_REPROVADA, admin.email(), "Arte reprovada: " + motivo.trim());
        }
        return paraDto(p, true);
    }

    @Transactional
    public PedidoDto estornar(Long id, String motivo, UsuarioLogado admin) {
        Pedido p = pedidos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Pedido não encontrado"));
        if (!RegrasStatus.podeEstornar(p.getStatus())) {
            throw ApiException.conflito("Pedido em " + p.getStatus() + " não pode ser estornado");
        }
        List<PagamentoPix> cobrancas = pagamentos.findByPedidoIdOrderByIdDesc(id);
        boolean houvePagamento = cobrancas.stream()
                .anyMatch(x -> x.getStatus() == StatusPix.PAGO || x.getStatus() == StatusPix.ESTORNADO);
        if (!houvePagamento) throw ApiException.conflito("Pedido sem PIX confirmado");
        for (PagamentoPix pg : cobrancas) {
            if (pg.getStatus() == StatusPix.PAGO) {
                estornoPix.estornar(pg.getId(), motivo);
                pg.setStatus(StatusPix.ESTORNADO);
            }
        }
        expirarCobrancasPendentes(p);
        mudarStatus(p, StatusPedido.CANCELADO, admin.email(), "Estorno PIX: " + motivo.trim());
        return paraDto(p, true);
    }

    @Transactional(readOnly = true)
    public List<DivergenciaDto> divergencias() {
        return eventos.findByResultadoNotOrderByRecebidoEmDesc("PROCESSADO").stream()
                .map(e -> new DivergenciaDto(e.getId(), e.getTxid(), e.getEndToEndId(), e.getResultado(),
                        e.getRecebidoEm(), e.getPayload()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VendasLinhaDto> vendas(LocalDate de, LocalDate ate) {
        var contam = EnumSet.of(StatusPedido.PAGO, StatusPedido.ARTE_EM_ANALISE, StatusPedido.ARTE_REPROVADA,
                StatusPedido.EM_PRODUCAO, StatusPedido.AGUARDANDO_SALDO, StatusPedido.PRONTO,
                StatusPedido.ENVIADO, StatusPedido.ENTREGUE);
        return itens.vendasPorProduto(de.atStartOfDay(), ate.plusDays(1).atStartOfDay(), contam).stream()
                .map(r -> new VendasLinhaDto((String) r[0], ((Number) r[1]).longValue(), (BigDecimal) r[2]))
                .toList();
    }

    // ================= Internos =================

    private void iniciarProducao(Pedido p, String usuario) {
        int dias = p.getItens().stream().mapToInt(i -> i.getProduto().getPrazoProducaoDias()).max().orElse(10);
        p.setPrazoPrometido(LocalDate.now().plusDays(dias));
        mudarStatus(p, StatusPedido.EM_PRODUCAO, usuario, "Produção iniciada. Prazo previsto: " + p.getPrazoPrometido());
    }

    public static BigDecimal valorEntrada(BigDecimal total) {
        return total.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal saldoDevedor(Pedido p) {
        BigDecimal pago = pagamentos.findByPedidoIdOrderByIdDesc(p.getId()).stream()
                .filter(pg -> pg.getStatus() == StatusPix.PAGO)
                .map(PagamentoPix::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal saldo = p.getTotal().subtract(pago);
        return saldo.signum() > 0 ? saldo.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2);
    }

    private Pedido pedidoDaArte(Long arteId) {
        return itens.findByArteId(arteId).stream().findFirst()
                .orElseThrow(() -> ApiException.invalida("Arte não vinculada a um pedido")).getPedido();
    }

    private Pedido carregar(UsuarioLogado u, Long id) {
        Pedido p = pedidos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Pedido não encontrado"));
        if (!u.admin() && !p.getUsuario().getId().equals(u.id())) {
            throw ApiException.naoEncontrado("Pedido não encontrado");
        }
        return p;
    }

    private void registrar(Pedido p, StatusPedido de, StatusPedido para, String usuario, String obs) {
        HistoricoStatus h = new HistoricoStatus();
        h.setPedido(p);
        h.setStatusDe(de);
        h.setStatusPara(para);
        h.setUsuario(usuario);
        h.setObservacao(obs == null ? null : (obs.length() > 500 ? obs.substring(0, 500) : obs));
        p.getHistorico().add(h);
    }

    private static String rotulo(StatusPedido s) {
        return s.name().replace('_', ' ').toLowerCase();
    }

    private PedidoResumoDto resumo(Pedido p) {
        return new PedidoResumoDto(p.getId(), p.getNumero(), p.getStatus(), p.getTotal(), p.getCriadoEm(),
                p.getUsuario().getNome(), p.getItens().size());
    }

    private PedidoDto paraDto(Pedido p, boolean admin) {
        List<ItemPedidoDto> its = p.getItens().stream().map(i -> new ItemPedidoDto(i.getId(), i.getProduto().getId(),
                i.getProduto().getNome(), i.getVariacao().getTamanho(), i.getVariacao().getCor(), i.getQuantidade(),
                i.getPrecoUnitario(), i.getArte() == null ? null : arteService.paraDto(i.getArte()))).toList();
        List<HistoricoDto> hist = p.getHistorico().stream()
                .map(h -> new HistoricoDto(h.getStatusDe(), h.getStatusPara(), h.getUsuario(), h.getEm(), h.getObservacao()))
                .toList();
        PixDto pix = pagamentos.findByPedidoIdOrderByIdDesc(p.getId()).stream().findFirst()
                .map(g -> new PixDto(g.getTxid(), g.getValor(), g.getQrPayload(), g.getExpiraEm(), g.getStatus()))
                .orElse(null);
        Usuario c = p.getUsuario();
        return new PedidoDto(p.getId(), p.getNumero(), p.getStatus(), p.getTotal(), p.getTipoEntrega(),
                p.getEnderecoEntrega(), p.getPrazoPrometido(), p.getCodigoRastreio(), p.getCriadoEm(),
                c.getNome(), c.getEmail(), admin ? c.getCelular() : null, its, hist, pix);
    }
}
