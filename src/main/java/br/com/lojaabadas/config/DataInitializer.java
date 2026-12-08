package br.com.lojaabadas.config;

import br.com.lojaabadas.model.*;
import br.com.lojaabadas.model.Enums.AreaArte;
import br.com.lojaabadas.model.Enums.Categoria;
import br.com.lojaabadas.model.Enums.Papel;
import br.com.lojaabadas.repo.Repos.ProdutoRepo;
import br.com.lojaabadas.repo.Repos.UsuarioRepo;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Cria o administrador inicial e alguns produtos de exemplo na primeira execução. */
@Component
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UsuarioRepo usuarios;
    private final ProdutoRepo produtos;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = props.getAdmin().getEmail().toLowerCase();
        if (!usuarios.existsByEmailIgnoreCase(email)) {
            Usuario a = new Usuario();
            a.setNome(props.getAdmin().getNome());
            a.setEmail(email);
            a.setSenhaHash(encoder.encode(props.getAdmin().getSenha()));
            a.setPapel(Papel.ADMIN);
            a.setAceiteTermosEm(LocalDateTime.now());
            usuarios.save(a);
            log.warn("Administrador criado: {} (troque a senha padrão antes de publicar o site)", email);
        }
        if (produtos.count() == 0) {
            produtos.save(abada());
            produtos.save(camisaTime());
            produtos.save(camisaPronta());
            log.info("Produtos de exemplo criados");
        }
    }

    private Produto abada() {
        Produto p = base("Abadá Bloco Personalizado", Categoria.ABADA, "45.00", true, 10,
                "Abadá em malha dry fit leve, estampa sublimada em toda a frente e costas. Pedido mínimo de 10 peças.");
        for (String t : new String[]{"P", "M", "G", "GG"}) {
            p.getVariacoes().add(var(p, t, "Branco", "#FFFFFF", "0"));
            p.getVariacoes().add(var(p, t, "Amarelo", "#FDD835", "0"));
        }
        area(p, AreaArte.FRENTE, "30", "40");
        area(p, AreaArte.COSTAS, "30", "40");
        return p;
    }

    private Produto camisaTime() {
        Produto p = base("Camisa de Futebol Personalizada", Categoria.CAMISA_FUTEBOL, "79.90", true, 1,
                "Camisa de poliéster para time ou torcida, com nome e número nas costas, escudo na frente e patrocinadores.");
        for (String t : new String[]{"P", "M", "G", "GG"}) {
            p.getVariacoes().add(var(p, t, "Azul", "#1E88E5", "0"));
            p.getVariacoes().add(var(p, t, "Vermelha", "#E53935", "0"));
            p.getVariacoes().add(var(p, t, "Verde", "#43A047", "0"));
        }
        p.getVariacoes().add(var(p, "XG", "Azul", "#1E88E5", "5"));
        p.getVariacoes().add(var(p, "XG", "Vermelha", "#E53935", "5"));
        area(p, AreaArte.FRENTE, "30", "40");
        area(p, AreaArte.COSTAS, "30", "40");
        area(p, AreaArte.MANGA_ESQ, "10", "10");
        area(p, AreaArte.MANGA_DIR, "10", "10");
        return p;
    }

    private Produto camisaPronta() {
        Produto p = base("Camisa Branca Lisa", Categoria.CAMISA_FUTEBOL, "35.00", false, 1,
                "Camisa lisa de poliéster, pronta para uso (sem personalização).");
        for (String t : new String[]{"P", "M", "G", "GG"}) {
            p.getVariacoes().add(var(p, t, "Branca", "#FFFFFF", "0"));
        }
        return p;
    }

    private Produto base(String nome, Categoria c, String preco, boolean personalizavel, int qtdMin, String desc) {
        Produto p = new Produto();
        p.setNome(nome);
        p.setCategoria(c);
        p.setPrecoBase(new BigDecimal(preco));
        p.setPersonalizavel(personalizavel);
        p.setQtdMinima(qtdMin);
        p.setDescricao(desc);
        p.setPrazoProducaoDias(personalizavel ? 10 : 2);
        return p;
    }

    private Variacao var(Produto p, String tam, String cor, String hex, String extra) {
        Variacao v = new Variacao();
        v.setProduto(p);
        v.setTamanho(tam);
        v.setCor(cor);
        v.setCorHex(hex);
        v.setPrecoAdicional(new BigDecimal(extra));
        v.setSku((p.getNome().substring(0, 3) + "-" + tam + "-" + cor.substring(0, 3)).toUpperCase());
        return v;
    }

    private void area(Produto p, AreaArte a, String larg, String alt) {
        AreaImprimivel ai = new AreaImprimivel();
        ai.setProduto(p);
        ai.setArea(a);
        ai.setLarguraCm(new BigDecimal(larg));
        ai.setAlturaCm(new BigDecimal(alt));
        p.getAreas().add(ai);
    }
}
