package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.AreaArte;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Área da peça onde a arte pode ser colocada, com medidas reais em centímetros. */
@Entity
@Table(name = "area_imprimivel")
@Getter
@Setter
public class AreaImprimivel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id")
    private Produto produto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AreaArte area;

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal larguraCm;

    @Column(nullable = false, precision = 6, scale = 1)
    private BigDecimal alturaCm;

    /** Imagem base opcional do molde (URL). */
    private String imagemBase;
}
