package br.com.lojaabadas.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
@Getter
@Setter
public class AppProperties {

    private String corsOrigens = "http://localhost:4200";
    private String uploadsDir = "./uploads";
    private Jwt jwt = new Jwt();
    private Admin admin = new Admin();
    private Pix pix = new Pix();
    private Editor editor = new Editor();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long expiracaoMinutos = 480;
    }

    @Getter
    @Setter
    public static class Admin {
        private String nome = "Lojista";
        private String email;
        private String senha;
    }

    @Getter
    @Setter
    public static class Pix {
        private int validadeMinutos = 30;
        private String chave = "+5511966252883";
        private String nomeRecebedor = "LOJA DE ABADAS";
        private String cidade = "SAO PAULO";
        private String webhookSecret = "";
    }

    @Getter
    @Setter
    public static class Editor {
        private int maxCaracteresTexto = 20;
        private int dpiMinimo = 150;
        private List<String> fontes = new ArrayList<>();
        private List<String> cores = new ArrayList<>();
    }
}
