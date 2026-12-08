package br.com.lojaabadas.service;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.Enums.Papel;
import br.com.lojaabadas.model.Usuario;
import br.com.lojaabadas.repo.Repos.UsuarioRepo;
import br.com.lojaabadas.security.JwtService;
import br.com.lojaabadas.util.CpfValidator;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int MAX_FALHAS = 5;
    private static final Duration JANELA = Duration.ofMinutes(15);

    private final UsuarioRepo usuarios;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final NotificacaoService notificacao;

    /** Falhas de login por e-mail (em memória; use Redis se houver mais de uma instância). */
    private final Map<String, Deque<Instant>> falhas = new ConcurrentHashMap<>();

    @Transactional
    public AuthResp cadastrar(CadastroReq r) {
        String cpf = r.cpf().replaceAll("\\D", "");
        if (!CpfValidator.valido(cpf)) {
            throw ApiException.invalida("CPF inválido");
        }
        String email = r.email().trim().toLowerCase();
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflito("E-mail já cadastrado");
        }
        if (usuarios.existsByCpf(cpf)) {
            throw ApiException.conflito("CPF já cadastrado");
        }
        Usuario u = new Usuario();
        u.setNome(r.nome().trim());
        u.setCpf(cpf);
        u.setEmail(email);
        u.setCelular(r.celular().replaceAll("\\D", ""));
        u.setSenhaHash(encoder.encode(r.senha()));
        u.setPapel(Papel.CLIENTE);
        u.setAceiteTermosEm(LocalDateTime.now());
        usuarios.save(u);
        return resposta(u);
    }

    public AuthResp login(LoginReq r) {
        String chave = r.email().trim().toLowerCase();
        verificarBloqueio(chave);
        Usuario u = usuarios.findByEmailIgnoreCase(chave).orElse(null);
        if (u == null || !encoder.matches(r.senha(), u.getSenhaHash())) {
            registrarFalha(chave);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos");
        }
        falhas.remove(chave);
        return resposta(u);
    }

    @Transactional
    public void recuperarSenha(RecuperarReq r) {
        // resposta sempre igual, exista o e-mail ou não (evita enumeração de usuários)
        usuarios.findByEmailIgnoreCase(r.email().trim()).ifPresent(u -> {
            u.setTokenRecuperacao(UUID.randomUUID().toString());
            u.setTokenExpiraEm(LocalDateTime.now().plusHours(1));
            notificacao.enviar(u.getEmail(), "Recuperação de senha",
                    "Use o link /redefinir-senha?token=" + u.getTokenRecuperacao() + " (válido por 1 hora)");
        });
    }

    @Transactional
    public void redefinirSenha(RedefinirReq r) {
        Usuario u = usuarios.findByTokenRecuperacao(r.token())
                .filter(x -> x.getTokenExpiraEm() != null && x.getTokenExpiraEm().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> ApiException.invalida("Link inválido ou expirado"));
        u.setSenhaHash(encoder.encode(r.senha()));
        u.setTokenRecuperacao(null);
        u.setTokenExpiraEm(null);
    }

    private AuthResp resposta(Usuario u) {
        return new AuthResp(jwt.gerar(u), new UsuarioDto(u.getId(), u.getNome(), u.getEmail(), u.getPapel()));
    }

    private void verificarBloqueio(String chave) {
        Deque<Instant> fila = falhas.get(chave);
        if (fila == null) {
            return;
        }
        synchronized (fila) {
            Instant limite = Instant.now().minus(JANELA);
            while (!fila.isEmpty() && fila.peekFirst().isBefore(limite)) {
                fila.pollFirst();
            }
            if (fila.size() >= MAX_FALHAS) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas. Tente novamente em alguns minutos.");
            }
        }
    }

    private void registrarFalha(String chave) {
        Deque<Instant> fila = falhas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        synchronized (fila) {
            fila.addLast(Instant.now());
        }
    }
}
