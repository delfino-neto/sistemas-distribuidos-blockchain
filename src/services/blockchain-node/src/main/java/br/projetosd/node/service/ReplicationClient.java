package br.projetosd.node.service;

import br.projetosd.common.model.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

// Cliente HTTP para replicação de blocos e sincronização entre nós
@Component
public class ReplicationClient {

    private static final Logger log = LoggerFactory.getLogger(ReplicationClient.class);
    private static final ParameterizedTypeReference<List<Block>> BLOCK_LIST_TYPE = new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public ReplicationClient(RestClient nodeRestClient) {
        this.restClient = nodeRestClient;
    }

    public boolean replicateBlock(String peerUrl, Block block) {
        String endpoint = trimSlash(peerUrl) + "/internal/replicate";
        try {
            restClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(block)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception ex) {
            log.warn("Falha ao replicar bloco {} para {}: {}", block.index(), peerUrl, ex.getMessage());
            return false;
        }
    }

    public Optional<List<Block>> fetchChain(String coordinatorUrl) {
        String endpoint = trimSlash(coordinatorUrl) + "/blocks";
        try {
            List<Block> chain = restClient.get()
                    .uri(endpoint)
                    .retrieve()
                    .body(BLOCK_LIST_TYPE);
            return Optional.ofNullable(chain);
        } catch (Exception ex) {
            log.warn("Falha ao buscar cadeia em {}: {}", coordinatorUrl, ex.getMessage());
            return Optional.empty();
        }
    }

    private String trimSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
