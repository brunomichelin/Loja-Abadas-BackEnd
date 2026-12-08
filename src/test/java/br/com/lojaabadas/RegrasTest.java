package br.com.lojaabadas;

import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.service.PedidoService;
import br.com.lojaabadas.service.RegrasStatus;
import br.com.lojaabadas.util.CpfValidator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static br.com.lojaabadas.model.Enums.StatusPedido.*;
import static org.junit.jupiter.api.Assertions.*;

class RegrasTest {

    @Test
    void cpfValido() {
        assertTrue(CpfValidator.valido("52998224725"));
    }

    @Test
    void cpfInvalido() {
        assertFalse(CpfValidator.valido("52998224726")); // dígito verificador errado
        assertFalse(CpfValidator.valido("11111111111")); // repetidos
        assertFalse(CpfValidator.valido("123"));
        assertFalse(CpfValidator.valido(null));
    }

    @Test
    void lojistaNaoPulaEtapasNemEntraEmProducaoSemArteAprovada() {
        // RN02: produção só por pagamento + arte aprovada (fluxo automático), nunca manual
        assertFalse(RegrasStatus.permitidoManual(AGUARDANDO_PAGAMENTO, EM_PRODUCAO));
        assertFalse(RegrasStatus.permitidoManual(PAGO, EM_PRODUCAO));
        assertFalse(RegrasStatus.permitidoManual(ARTE_EM_ANALISE, EM_PRODUCAO));
        assertFalse(RegrasStatus.permitidoManual(AGUARDANDO_PAGAMENTO, PAGO)); // pago só pelo PIX
    }

    @Test
    void transicoesManuaisPermitidas() {
        assertTrue(RegrasStatus.permitidoManual(EM_PRODUCAO, PRONTO));
        assertFalse(RegrasStatus.permitidoManual(AGUARDANDO_SALDO, ENVIADO));
        assertFalse(RegrasStatus.permitidoManual(AGUARDANDO_SALDO, ENTREGUE));
        assertTrue(RegrasStatus.permitidoManual(PRONTO, ENVIADO));
        assertTrue(RegrasStatus.permitidoManual(PRONTO, ENTREGUE)); // retirada na loja
        assertTrue(RegrasStatus.permitidoManual(ENVIADO, ENTREGUE));
        assertTrue(RegrasStatus.permitidoManual(AGUARDANDO_PAGAMENTO, CANCELADO));
        assertFalse(RegrasStatus.permitidoManual(ENTREGUE, CANCELADO));
    }

    @Test
    void estornoSoDepoisDoPagamento() {
        for (StatusPedido s : new StatusPedido[]{AGUARDANDO_PAGAMENTO, EXPIRADO, CANCELADO, ENTREGUE, ENVIADO}) {
            assertFalse(RegrasStatus.podeEstornar(s), s.name());
        }
        for (StatusPedido s : new StatusPedido[]{PAGO, ARTE_EM_ANALISE, EM_PRODUCAO, AGUARDANDO_SALDO, PRONTO}) {
            assertTrue(RegrasStatus.podeEstornar(s), s.name());
        }
    }

    @Test
    void entradaMetadeTotalComArredondamentoEmCentavos() {
        assertEquals(new BigDecimal("50.50"), PedidoService.valorEntrada(new BigDecimal("101.00")));
        assertEquals(new BigDecimal("50.51"), PedidoService.valorEntrada(new BigDecimal("101.01")));
    }
}
