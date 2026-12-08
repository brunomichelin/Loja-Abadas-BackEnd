package br.com.lojaabadas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "variacao")
@Getter
@Setter
public class Variacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id")
    private Produto produto;

    @Column(nullable = false)
    private String tamanho;

    @Column(nullable = false)
    private String cor;

    /** Cor da peça usada como fundo na pré-visualização (ex.: #1E88E5). */
    private String corHex;

    private String sku;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precoAdicional = BigDecimal.ZERO;

    /** Variação desativada some do catálogo mas continua válida em pedidos antigos. */
    @Column(nullable = false)
    private boolean ativa = true;
}
