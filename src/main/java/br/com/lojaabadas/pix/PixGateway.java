package br.com.lojaabadas.pix;

import java.math.BigDecimal;
import java.util.Optional;

/** Contrato usado pela geração de PIX por chave e por futuras integrações com PSP. */
public interface PixGateway {

    /** Cria uma cobrança imediata (cob) e devolve o código "copia e cola" (BR Code). */
    PixCobranca criar(String txid, BigDecimal valor, int validadeSegundos, String descricao);

    /** Consulta a cobrança no PSP; vazio se ainda não foi paga (usado na reconciliação). */
    Optional<PixConfirmacao> consultar(String txid);

    /** Devolução (estorno) total do PIX recebido. */
    void estornar(String endToEndId, BigDecimal valor, String motivo);

    record PixCobranca(String qrPayload, String idPsp) {
    }

    record PixConfirmacao(BigDecimal valor, String endToEndId) {
    }
}
