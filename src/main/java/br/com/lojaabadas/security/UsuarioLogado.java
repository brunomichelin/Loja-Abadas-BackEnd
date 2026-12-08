package br.com.lojaabadas.security;

import br.com.lojaabadas.model.Enums.Papel;

/** Principal colocado no SecurityContext a partir do token JWT. */
public record UsuarioLogado(Long id, String email, Papel papel) {
    public boolean admin() {
        return papel == Papel.ADMIN;
    }
}
