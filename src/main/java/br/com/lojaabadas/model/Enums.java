package br.com.lojaabadas.model;

/** Enumerações do domínio, agrupadas em um único arquivo. */
public final class Enums {
    private Enums() {
    }

    public enum Papel { CLIENTE, ADMIN }

    public enum Categoria { ABADA, CAMISA_FUTEBOL }

    public enum AreaArte { FRENTE, COSTAS, MANGA_ESQ, MANGA_DIR, GOLA }

    public enum StatusArte { RASCUNHO, ENVIADA, APROVADA, REPROVADA }

    public enum TipoArquivo { ORIGINAL, PREVIA }

    public enum TipoEntrega { RETIRADA, ENTREGA }

    public enum StatusPix { PENDENTE, PAGO, EXPIRADO, ESTORNADO }

    public enum TipoParcela { ENTRADA, SALDO }

    public enum StatusPedido {
        AGUARDANDO_PAGAMENTO,
        PAGO,
        ARTE_EM_ANALISE,
        ARTE_REPROVADA,
        EM_PRODUCAO,
        AGUARDANDO_SALDO,
        PRONTO,
        ENVIADO,
        ENTREGUE,
        EXPIRADO,
        CANCELADO
    }
}
