package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.Categoria;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "produto")
@Getter
@Setter
public class Produto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(length = 2000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Categoria categoria;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal precoBase;

    /** Só produto personalizável abre o editor de arte. */
    @Column(nullable = false)
    private boolean personalizavel;

    @Column(nullable = false)
    private int qtdMinima = 1;

    @Column(nullable = false)
    private int prazoProducaoDias = 10;

    private String imagemUrl;

    @Column(length = 10485760)
    private byte[] imagemDados;

    @Column(length = 100)
    private String imagemTipoMime;

    @Column(nullable = false)
    private boolean ativo = true;

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<Variacao> variacoes = new ArrayList<>();

    @OneToMany(mappedBy = "produto", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<AreaImprimivel> areas = new ArrayList<>();
}
