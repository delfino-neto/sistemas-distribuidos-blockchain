package br.projetosd.web;

import br.projetosd.web.config.WebProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import java.security.Security;

@SpringBootApplication
@EnableConfigurationProperties(WebProperties.class)
public class WebAppApplication {

    public static void main(String[] args) {
        // Evita cache DNS longo na JVM quando contêineres Docker param ou reiniciam
        Security.setProperty("networkaddress.cache.ttl", "1");
        Security.setProperty("networkaddress.cache.negative.ttl", "0");
        SpringApplication.run(WebAppApplication.class, args);
    }
}
