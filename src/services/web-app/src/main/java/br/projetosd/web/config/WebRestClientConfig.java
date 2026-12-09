package br.projetosd.web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

// Clientes HTTP separados: timeout curto para leitura/status e maior para escrita com replicação
@Configuration
public class WebRestClientConfig {

    @Bean("readRestClient")
    public RestClient readRestClient(WebProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int readMs = properties.getReadTimeoutMs();
        factory.setConnectTimeout(Duration.ofMillis(Math.min(1000, readMs)));
        factory.setReadTimeout(Duration.ofMillis(readMs));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultHeader("Connection", "close")
                .build();
    }

    @Bean("writeRestClient")
    public RestClient writeRestClient(WebProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(1500));
        factory.setReadTimeout(Duration.ofMillis(properties.getWriteTimeoutMs()));
        return RestClient.builder()
                .requestFactory(factory)
                .defaultHeader("Connection", "close")
                .build();
    }
}
