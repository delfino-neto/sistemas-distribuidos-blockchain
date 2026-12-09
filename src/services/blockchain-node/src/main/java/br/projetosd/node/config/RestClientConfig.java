package br.projetosd.node.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

// Configura RestClient com timeout curto para detecção rápida de réplicas offline
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient nodeRestClient(NodeProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int readMs = properties.getHttpTimeoutMs();
        int connectMs = Math.min(1000, readMs);
        factory.setConnectTimeout(Duration.ofMillis(connectMs));
        factory.setReadTimeout(Duration.ofMillis(readMs));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultHeader("Connection", "close")
                .build();
    }
}
