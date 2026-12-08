package br.com.lojaabadas.web;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.dto.Dtos.WebhookPixReq;
import br.com.lojaabadas.service.PixService;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.codec.Utf8;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.security.MessageDigest;
import java.util.Map;

/**
 * Recebe o aviso de pagamento do PSP. Aqui a autenticação é feita por um segredo compartilhado
 * (cabeçalho X-Webhook-Secret). Se o seu PSP usa assinatura ou mTLS, valide isso neste ponto.
 * Sem segredo configurado, todas as chamadas são recusadas (falha segura).
 */
@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
public class WebhookController {

    private final PixService pix;
    private final AppProperties props;
    private final ObjectMapper json;

    @PostMapping("/pix")
    public ResponseEntity<Map<String, String>> pix(@RequestHeader(value = "X-Webhook-Secret", required = false) String segredo,
                                                   @Valid @RequestBody WebhookPixReq req) {
        String esperado = props.getPix().getWebhookSecret();
        if (esperado == null || esperado.isBlank() || segredo == null
                || !MessageDigest.isEqual(Utf8.encode(esperado), Utf8.encode(segredo))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("erro", "Não autorizado"));
        }
        try {
            String resultado = pix.processar(req, json.writeValueAsString(req));
            return ResponseEntity.ok(Map.of("resultado", resultado));
        } catch (DataIntegrityViolationException e) {
            // mesma notificação chegando em paralelo: a outra já foi gravada
            return ResponseEntity.ok(Map.of("resultado", "JA_PROCESSADO"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("erro", "Payload inválido"));
        }
    }
}
