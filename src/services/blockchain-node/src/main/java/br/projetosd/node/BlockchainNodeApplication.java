package br.projetosd.node;

import br.projetosd.node.config.NodeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import java.security.Security;

@SpringBootApplication
@EnableConfigurationProperties(NodeProperties.class)
public class BlockchainNodeApplication {

    public static void main(String[] args) {
        // Evita cache DNS longo na JVM quando contêineres Docker reiniciam
        Security.setProperty("networkaddress.cache.ttl", "1");
        Security.setProperty("networkaddress.cache.negative.ttl", "0");
        SpringApplication.run(BlockchainNodeApplication.class, args);
    }
}
