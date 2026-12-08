package br.com.lojaabadas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Auditoria de cada aviso de pagamento recebido; o endToEndId único garante idempotência. */
@Entity
@Table(name = "evento_webhook")
@Getter
@Setter
public class EventoWebhook {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String endToEndId;

    private String txid;

    @Column(length = 4000)
    private String payload;

    /** PROCESSADO, DUPLICADO, DIVERGENTE_VALOR, TXID_DESCONHECIDO ou PEDIDO_CANCELADO. */
    @Column(nullable = false)
    private String resultado;

    @Column(nullable = false)
    private LocalDateTime recebidoEm = LocalDateTime.now();
}
