package br.projetosd.web.client;

import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.web.config.WebProperties;
import br.projetosd.web.dto.NodeStatusDto;
import br.projetosd.web.dto.NodeValidationEntryDto;
import br.projetosd.web.service.BlockchainUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

// Cliente HTTP para os nós da blockchain com failover rápido e timeouts rígidos
@Component
public class BlockchainGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(BlockchainGatewayClient.class);
    private static final ParameterizedTypeReference<List<Block>> BLOCK_LIST_TYPE = new ParameterizedTypeReference<>() {};
    private static final long COORDINATOR_PREFERENCE_MS = 350;

    private final RestClient readClient;
    private final RestClient writeClient;
    private final WebProperties properties;
    private final ObjectMapper objectMapper;
    private final ExecutorService executor = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "blockchain-gateway-io");
        thread.setDaemon(true);
        return thread;
    });

    public BlockchainGatewayClient(
            @Qualifier("readRestClient") RestClient readClient,
            @Qualifier("writeRestClient") RestClient writeClient,
            WebProperties properties,
            ObjectMapper objectMapper
    ) {
        this.readClient = readClient;
        this.writeClient = writeClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    // Consulta os nós em paralelo com preferência rápida pelo coordenador e failover imediato (T10)
    public ChainReadResult readChainWithFailover() {
        List<WebProperties.NodeTarget> nodes = properties.getNodes();
        if (nodes.isEmpty()) {
            throw new BlockchainUnavailableException("Nenhum nó disponível.");
        }

        List<Future<ChainReadResult>> futures = nodes.stream()
                .map(node -> executor.submit(() -> new ChainReadResult(node.getId(), fetchBlocks(node.getUrl()))))
                .toList();

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(1500, properties.getReadTimeoutMs()));
        try {
            // Tenta primeiro o coordenador por uma janela curta antes de recorrer às réplicas já consultadas
            Future<ChainReadResult> primary = futures.get(0);
            try {
                return primary.get(COORDINATOR_PREFERENCE_MS, TimeUnit.MILLISECONDS);
            } catch (TimeoutException ex) {
                log.warn("Coordenador lento/indisponível na leitura; aplicando failover para réplicas.");
            } catch (Exception ex) {
                log.warn("Falha na leitura em {}: {}", nodes.get(0).getId(), rootMessage(ex));
            }

            // Busca o primeiro resultado válido entre as réplicas
            for (int i = 1; i < futures.size(); i++) {
                long remainingMs = remainingMillis(deadlineNanos);
                if (remainingMs <= 0) {
                    break;
                }
                try {
                    return futures.get(i).get(remainingMs, TimeUnit.MILLISECONDS);
                } catch (Exception ex) {
                    log.warn("Falha na leitura em {}: {}", nodes.get(i).getId(), rootMessage(ex));
                }
            }

            // Última tentativa caso o coordenador tenha respondido após as réplicas falharem
            long remainingMs = remainingMillis(deadlineNanos);
            if (remainingMs > 0 && !primary.isDone()) {
                try {
                    return primary.get(remainingMs, TimeUnit.MILLISECONDS);
                } catch (Exception ex) {
                    log.warn("Falha final em {}: {}", nodes.get(0).getId(), rootMessage(ex));
                }
            }

            throw new BlockchainUnavailableException("Nenhum nó disponível.");
        } finally {
            futures.forEach(f -> f.cancel(true));
        }
    }

    // Lê a cadeia de um nó específico com limite de tempo
    public ChainReadResult readChainFromNode(String nodeId) {
        WebProperties.NodeTarget target = properties.getNodes().stream()
                .filter(n -> n.getId().equalsIgnoreCase(nodeId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nó desconhecido: " + nodeId));
        try {
            List<Block> blocks = runWithTimeout(
                    () -> fetchBlocks(target.getUrl()),
                    Math.max(1500, properties.getReadTimeoutMs())
            );
            return new ChainReadResult(target.getId(), blocks);
        } catch (Exception ex) {
            throw new BlockchainUnavailableException("Nó " + target.getId() + " indisponível.");
        }
    }

    // Lê a cadeia diretamente do coordenador antes de validar escrita
    public List<Block> readChainFromCoordinator() {
        try {
            return runWithTimeout(
                    () -> fetchBlocks(properties.getCoordinatorUrl()),
                    Math.max(1500, properties.getReadTimeoutMs())
            );
        } catch (Exception ex) {
            throw new BlockchainUnavailableException("Escrita bloqueada: coordenador indisponível.");
        }
    }

    // Envia escrita ao coordenador com timeout adequado para replicação (RD04/RD05)
    public Block writeBlock(BlockData data) {
        String endpoint = trimSlash(properties.getCoordinatorUrl()) + "/blocks";
        try {
            Block created = runWithTimeout(() -> writeClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(data)
                    .retrieve()
                    .body(Block.class), properties.getWriteTimeoutMs() + 1000L);
            if (created == null) {
                throw new BlockchainUnavailableException("Resposta vazia do coordenador.");
            }
            return created;
        } catch (RestClientResponseException ex) {
            String message = extractErrorMessage(ex.getResponseBodyAsString(), "Erro na escrita.");
            if (ex.getStatusCode().value() == 400) {
                throw new IllegalArgumentException(message);
            }
            throw new BlockchainUnavailableException(message);
        } catch (IllegalArgumentException | BlockchainUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            if (ex.getCause() instanceof RestClientResponseException rcre) {
                String message = extractErrorMessage(rcre.getResponseBodyAsString(), "Erro na escrita.");
                if (rcre.getStatusCode().value() == 400) {
                    throw new IllegalArgumentException(message);
                }
                throw new BlockchainUnavailableException(message);
            }
            throw new BlockchainUnavailableException("Escrita bloqueada: coordenador indisponível.");
        }
    }

    // Consulta disponibilidade dos 3 nós em paralelo com prazo rígido (RF08)
    public List<NodeStatusDto> checkAllNodesStatus() {
        List<WebProperties.NodeTarget> nodes = properties.getNodes();
        List<Future<NodeStatusDto>> futures = nodes.stream()
                .map(node -> executor.submit(() -> checkSingleNode(node)))
                .toList();

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(1500, properties.getReadTimeoutMs()));
        List<NodeStatusDto> results = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            WebProperties.NodeTarget node = nodes.get(i);
            Future<NodeStatusDto> future = futures.get(i);
            try {
                long remainingMs = Math.max(1, remainingMillis(deadlineNanos));
                results.add(future.get(remainingMs, TimeUnit.MILLISECONDS));
            } catch (Exception ex) {
                future.cancel(true);
                results.add(new NodeStatusDto(node.getId(), node.getRole(), false, null, "Indisponível"));
            }
        }
        return results;
    }

    // Valida integridade dos 3 nós em paralelo com prazo rígido (RF06/T08)
    public List<NodeValidationEntryDto> validateAllNodes() {
        List<WebProperties.NodeTarget> nodes = properties.getNodes();
        List<Future<NodeValidationEntryDto>> futures = nodes.stream()
                .map(node -> executor.submit(() -> validateSingleNode(node)))
                .toList();

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(1500, properties.getReadTimeoutMs()));
        List<NodeValidationEntryDto> results = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            WebProperties.NodeTarget node = nodes.get(i);
            Future<NodeValidationEntryDto> future = futures.get(i);
            try {
                long remainingMs = Math.max(1, remainingMillis(deadlineNanos));
                results.add(future.get(remainingMs, TimeUnit.MILLISECONDS));
            } catch (Exception ex) {
                future.cancel(true);
                results.add(NodeValidationEntryDto.offline(node.getId(), node.getRole()));
            }
        }
        return results;
    }

    public record ChainReadResult(String sourceNodeId, List<Block> blocks) {
    }

    private NodeStatusDto checkSingleNode(WebProperties.NodeTarget node) {
        try {
            List<Block> blocks = fetchBlocks(node.getUrl());
            return new NodeStatusDto(node.getId(), node.getRole(), true, blocks.size(), "Disponível");
        } catch (Exception ex) {
            return new NodeStatusDto(node.getId(), node.getRole(), false, null, "Indisponível");
        }
    }

    private NodeValidationEntryDto validateSingleNode(WebProperties.NodeTarget node) {
        try {
            ValidationResult validation = readClient.get()
                    .uri(trimSlash(node.getUrl()) + "/validate")
                    .retrieve()
                    .body(ValidationResult.class);
            return validation != null
                    ? NodeValidationEntryDto.fromValidation(node.getRole(), validation)
                    : NodeValidationEntryDto.offline(node.getId(), node.getRole());
        } catch (Exception ex) {
            return NodeValidationEntryDto.offline(node.getId(), node.getRole());
        }
    }

    private List<Block> fetchBlocks(String baseUrl) {
        List<Block> blocks = readClient.get()
                .uri(trimSlash(baseUrl) + "/blocks")
                .retrieve()
                .body(BLOCK_LIST_TYPE);
        return blocks != null ? blocks : List.of();
    }

    private <T> T runWithTimeout(Callable<T> task, long timeoutMs) throws Exception {
        Future<T> future = executor.submit(task);
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception ex) {
            future.cancel(true);
            throw ex;
        }
    }

    private long remainingMillis(long deadlineNanos) {
        return TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
    }

    private String rootMessage(Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }

    private String extractErrorMessage(String body, String fallback) {
        if (body == null || body.isBlank()) {
            return fallback;
        }
        try {
            JsonNode json = objectMapper.readTree(body);
            if (json.has("message") && !json.get("message").asText().isBlank()) {
                return json.get("message").asText();
            }
        } catch (Exception ignored) {
            // Mantém fallback se corpo não for JSON
        }
        return fallback;
    }

    private String trimSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
