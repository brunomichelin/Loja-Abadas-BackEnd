package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.AreaArte;
import br.com.lojaabadas.model.Enums.TipoArquivo;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "arquivo_arte")
@Getter
@Setter
public class ArquivoArte {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "arte_id")
    private Arte arte;

    /** Nome do arquivo no disco (UUID + extensão). Nunca o nome enviado pelo cliente. */
    @Column(nullable = false)
    private String caminho;

    private String nomeOriginal;

    @Column(nullable = false)
    private String tipoMime;

    private long tamanho;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoArquivo tipo;

    /** Preenchido nas prévias (uma por área). */
    @Enumerated(EnumType.STRING)
    private AreaArte area;
}
