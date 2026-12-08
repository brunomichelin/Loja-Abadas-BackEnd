package br.com.lojaabadas.web;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService auth;

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResp cadastro(@Valid @RequestBody CadastroReq r) {
        return auth.cadastrar(r);
    }

    @PostMapping("/login")
    public AuthResp login(@Valid @RequestBody LoginReq r) {
        return auth.login(r);
    }

    @PostMapping("/recuperar-senha")
    public ResponseEntity<Map<String, String>> recuperar(@Valid @RequestBody RecuperarReq r) {
        auth.recuperarSenha(r);
        return ResponseEntity.ok(Map.of("mensagem", "Se o e-mail existir, enviaremos um link de recuperação."));
    }

    @PostMapping("/redefinir-senha")
    public ResponseEntity<Map<String, String>> redefinir(@Valid @RequestBody RedefinirReq r) {
        auth.redefinirSenha(r);
        return ResponseEntity.ok(Map.of("mensagem", "Senha alterada com sucesso."));
    }
}
