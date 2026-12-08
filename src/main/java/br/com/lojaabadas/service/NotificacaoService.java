package br.com.lojaabadas.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Envio de e-mails ao cliente (RF57, RF66). Nesta versão apenas registra no log;
 * para enviar de verdade, adicione spring-boot-starter-mail e use JavaMailSender aqui.
 */
@Service
public class NotificacaoService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoService.class);

    public void enviar(String para, String assunto, String corpo) {
        log.info("[E-MAIL] para={} | assunto={} | {}", para, assunto, corpo);
    }
}
