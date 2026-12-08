package br.com.lojaabadas.pix;

import br.com.lojaabadas.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChavePixGatewayTest {

    @Test
    void geraBrCodeComChaveCelularValorEChecksumValidos() {
        ChavePixGateway gateway = new ChavePixGateway(new AppProperties());
        String payload = gateway.criar("LJ0123456789abcdef0123456789abcd",
                new BigDecimal("125.50"), 1800, "Pedido").qrPayload();

        assertTrue(payload.startsWith("000201010211"));
        assertTrue(payload.contains("0014br.gov.bcb.pix"));
        assertTrue(payload.contains("0114+5511966252883"));
        assertTrue(payload.contains("5406125.50"));
        assertTrue(payload.contains("5303986"));
        assertTrue(payload.contains("5802BR"));
        assertTrue(gateway.payloadAtual(payload, "LJ0123456789abcdef0123456789abcd", new BigDecimal("125.50")));
        assertFalse(gateway.payloadAtual("pix.simulado.exemplo/cob/txid",
                "LJ0123456789abcdef0123456789abcd", new BigDecimal("125.50")));
        String semCrc = payload.substring(0, payload.length() - 4);
        assertEquals(String.format("%04X", ChavePixGateway.crc16(semCrc)), payload.substring(payload.length() - 4));
    }

    @Test
    void normalizaChaveCelularComMascara() {
        assertEquals("+5511966252883", ChavePixGateway.normalizarChave("(11) 96625-2883"));
        assertEquals("+55 (11) 96625-2883", ChavePixGateway.formatarChave("+5511966252883"));
    }
}
