package br.com.lojaabadas.service;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.dto.Dtos.PixDto;
import br.com.lojaabadas.dto.Dtos.WebhookPixReq;
import br.com.lojaabadas.model.Enums.Papel;
import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.model.Enums.StatusPix;
import br.com.lojaabadas.model.Enums.TipoParcela;
import br.com.lojaabadas.model.PagamentoPix;
import br.com.lojaabadas.model.Pedido;
import br.com.lojaabadas.model.Usuario;
import br.com.lojaabadas.pix.PixGateway;
import br.com.lojaabadas.repo.Repos.EventoWebhookRepo;
import br.com.lojaabadas.repo.Repos.PagamentoPixRepo;
import br.com.lojaabadas.repo.Repos.PedidoRepo;
import br.com.lojaabadas.security.UsuarioLogado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PixServiceTest {

    @Mock PedidoRepo pedidos;
    @Mock PagamentoPixRepo pagamentos;
    @Mock EventoWebhookRepo eventos;
    @Mock PedidoService pedidoService;
    @Mock PixGateway gateway;

    private AppProperties props;
    private PixService service;
    private UsuarioLogado cliente;

    @BeforeEach
    void setUp() {
        props = new AppProperties();
        props.getPix().setValidadeMinutos(30);
        service = new PixService(pedidos, pagamentos, eventos, pedidoService, gateway, props);
        cliente = new UsuarioLogado(7L, "cliente@loja.test", Papel.CLIENTE);
    }

    @Test
    void geraPixDaEntradaComMetadeDoTotal() {
        Pedido pedido = pedido(StatusPedido.AGUARDANDO_PAGAMENTO, "101.01");
        when(pedidos.findById(9L)).thenReturn(Optional.of(pedido));
        when(pagamentos.findByPedidoIdOrderByIdDesc(9L)).thenReturn(List.of());
        when(gateway.criar(anyString(), any(BigDecimal.class), anyInt(), anyString()))
                .thenReturn(new PixGateway.PixCobranca("brcode", "psp-id"));

        PixDto pix = service.gerar(cliente, 9L);

        assertEquals(new BigDecimal("50.51"), pix.valor());
        verify(pagamentos).save(argThat(p -> p.getParcela() == TipoParcela.ENTRADA
                && p.getValor().equals(new BigDecimal("50.51"))));
    }

    @Test
    void geraPixSomenteDoSaldoQuandoProdutoEstaPronto() {
        Pedido pedido = pedido(StatusPedido.AGUARDANDO_SALDO, "101.01");
        PagamentoPix entrada = pagamento(StatusPix.PAGO, TipoParcela.ENTRADA, "50.51");
        when(pedidos.findById(9L)).thenReturn(Optional.of(pedido));
        when(pedidoService.saldoDevedor(pedido)).thenReturn(new BigDecimal("50.50"));
        when(pagamentos.findByPedidoIdOrderByIdDesc(9L)).thenReturn(List.of(entrada));
        when(gateway.criar(anyString(), any(BigDecimal.class), anyInt(), anyString()))
                .thenReturn(new PixGateway.PixCobranca("brcode", "psp-id"));

        PixDto pix = service.gerar(cliente, 9L);

        assertEquals(new BigDecimal("50.50"), pix.valor());
        verify(pagamentos).save(argThat(p -> p.getParcela() == TipoParcela.SALDO
                && p.getValor().equals(new BigDecimal("50.50"))));
    }

    @Test
    void confirmaSaldoEProntoSemReiniciarProducao() {
        Pedido pedido = pedido(StatusPedido.AGUARDANDO_SALDO, "100.00");
        PagamentoPix saldo = pagamento(StatusPix.PENDENTE, TipoParcela.SALDO, "50.00");
        saldo.setPedido(pedido);
        saldo.setTxid("saldo-txid");
        when(eventos.existsByEndToEndId("e2e-saldo")).thenReturn(false);
        when(pagamentos.findByTxid("saldo-txid")).thenReturn(Optional.of(saldo));

        String resultado = service.processar(new WebhookPixReq("saldo-txid", new BigDecimal("50.00"), "e2e-saldo"), "teste");

        assertEquals("PROCESSADO", resultado);
        assertEquals(StatusPix.PAGO, saldo.getStatus());
        verify(pedidoService).confirmarSaldo(pedido);
        verify(pedidoService, never()).confirmarPagamento(pedido);
    }

    private Pedido pedido(StatusPedido status, String total) {
        Usuario usuario = new Usuario();
        usuario.setId(7L);
        Pedido pedido = new Pedido();
        pedido.setId(9L);
        pedido.setUsuario(usuario);
        pedido.setNumero("P-9");
        pedido.setStatus(status);
        pedido.setTotal(new BigDecimal(total));
        return pedido;
    }

    private PagamentoPix pagamento(StatusPix status, TipoParcela parcela, String valor) {
        PagamentoPix pagamento = new PagamentoPix();
        pagamento.setStatus(status);
        pagamento.setParcela(parcela);
        pagamento.setValor(new BigDecimal(valor));
        pagamento.setExpiraEm(LocalDateTime.now().plusMinutes(10));
        return pagamento;
    }
}
