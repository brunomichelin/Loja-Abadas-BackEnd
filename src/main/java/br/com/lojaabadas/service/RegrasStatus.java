package br.com.lojaabadas.service;

import br.com.lojaabadas.model.Enums.StatusPedido;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static br.com.lojaabadas.model.Enums.StatusPedido.*;

/**
 * Transições que o lojista pode fazer manualmente. As demais acontecem por regra:
 * pagamento (PAGO), análise de arte (ARTE_EM_ANALISE, ARTE_REPROVADA, EM_PRODUCAO), saldo (AGUARDANDO_SALDO)
 * e expiração do PIX (EXPIRADO).
 * Por RN02, o pedido só entra em produção por pagamento confirmado e arte aprovada.
 */
public final class RegrasStatus {
    private RegrasStatus() {
    }

    private static final Map<StatusPedido, Set<StatusPedido>> MANUAL = Map.of(
            AGUARDANDO_PAGAMENTO, EnumSet.of(CANCELADO),
            EM_PRODUCAO, EnumSet.of(PRONTO),
            PRONTO, EnumSet.of(ENVIADO, ENTREGUE),
            ENVIADO, EnumSet.of(ENTREGUE)
    );

    public static boolean permitidoManual(StatusPedido de, StatusPedido para) {
        return MANUAL.getOrDefault(de, Set.of()).contains(para);
    }

    /** Estorno só faz sentido depois do pagamento confirmado. */
    public static boolean podeEstornar(StatusPedido s) {
        return s == PAGO || s == ARTE_EM_ANALISE || s == ARTE_REPROVADA || s == EM_PRODUCAO
                || s == AGUARDANDO_SALDO || s == PRONTO;
    }
}
