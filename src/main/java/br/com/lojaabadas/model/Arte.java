package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.StatusArte;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "arte")
@Getter
@Setter
public class Arte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id")
    private Produto produto;

    /** JSON estruturado com todas as áreas, elementos (texto, número, imagem) e posições. */
    @Column(nullable = false, length = 200000)
    private String jsonElementos;

    /** Observações do cliente sobre fonte, tamanho e ajustes da arte. */
    @Column(length = 2000)
    private String observacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusArte status = StatusArte.RASCUNHO;

    private String motivoReprovacao;

    @Column(nullable = false)
    private int versao = 1;

    /** Aceite do cliente: "conferi nomes, números e escrita". */
    private LocalDateTime confirmadaEm;

    /** Preenchido ao pagar: a arte não pode mais ser editada pelo cliente. */
    private LocalDateTime congeladaEm;

    @Column(nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();

    @OneToMany(mappedBy = "arte", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ArquivoArte> arquivos = new ArrayList<>();

    @OneToMany(mappedBy = "arte", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<ListaNome> lista = new ArrayList<>();
}
