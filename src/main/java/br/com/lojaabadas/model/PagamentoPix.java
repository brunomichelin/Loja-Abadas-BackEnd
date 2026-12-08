package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.StatusPix;
import br.com.lojaabadas.model.Enums.TipoParcela;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagamento_pix")
@Getter
@Setter
public class PagamentoPix {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Column(nullable = false, unique = true, length = 35)
    private String txid;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPix status = StatusPix.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private TipoParcela parcela;

    /** Código "copia e cola" (BR Code); o front gera o QR Code a partir dele. */
    @Column(nullable = false, length = 1000)
    private String qrPayload;

    @Column(nullable = false)
    private LocalDateTime expiraEm;

    private LocalDateTime pagoEm;

    /** endToEndId do pagamento confirmado (identificador no PSP/Banco Central). */
    private String idPsp;

    @Column(nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();
}
