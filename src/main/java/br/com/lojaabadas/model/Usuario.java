package br.com.lojaabadas.model;

import br.com.lojaabadas.model.Enums.Papel;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
@Getter
@Setter
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    /** Somente dígitos. Nulo para o administrador criado pelo seed. */
    @Column(unique = true, length = 11)
    private String cpf;

    @Column(nullable = false, unique = true)
    private String email;

    private String celular;

    @Column(nullable = false)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Papel papel = Papel.CLIENTE;

    private LocalDateTime aceiteTermosEm;

    @Column(nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();

    private String tokenRecuperacao;
    private LocalDateTime tokenExpiraEm;
}
