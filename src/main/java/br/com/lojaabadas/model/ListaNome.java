package br.com.lojaabadas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Linha da lista de nomes/números de camisas de time ou lote de abadás. */
@Entity
@Table(name = "lista_nome")
@Getter
@Setter
public class ListaNome {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "arte_id")
    private Arte arte;

    private String nome;
    private String numero;
    private String tamanho;
}
