package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.StatusPedido;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "historico_status")
@Getter
@Setter
public class HistoricoStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Enumerated(EnumType.STRING)
    private StatusPedido statusDe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPedido statusPara;

    /** E-mail do responsável ou "sistema". */
    private String usuario;

    @Column(nullable = false)
    private LocalDateTime em = LocalDateTime.now();

    @Column(length = 500)
    private String observacao;
}
