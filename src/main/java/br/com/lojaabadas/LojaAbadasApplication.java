package br.com.lojaabadas;

import br.com.lojaabadas.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(AppProperties.class)
@EnableJpaRepositories(considerNestedRepositories = true)
public class LojaAbadasApplication {
    public static void main(String[] args) {
        SpringApplication.run(LojaAbadasApplication.class, args);
    }
}
