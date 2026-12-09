package br.projetosd.web;

import br.projetosd.common.model.Block;
import br.projetosd.web.client.BlockchainGatewayClient;
import br.projetosd.web.config.WebProperties;
import br.projetosd.web.dto.NodeStatusDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockchainGatewayFailoverTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<HttpServer> servers = new ArrayList<>();

    @AfterEach
    void tearDown() {
        servers.forEach(s -> s.stop(0));
        servers.clear();
    }

    @Test
    void shouldFailoverFastToReplicaWhenCoordinatorHangs() throws Exception {
        byte[] genesisJson = objectMapper.writeValueAsBytes(List.of(Block.genesis()));

        // Simula coordenador travado (ex: DNS/rede lenta) e réplicas saudáveis
        HttpServer slowCoordinator = startServer("/blocks", exchange -> {
            try {
                Thread.sleep(5000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(200, genesisJson.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(genesisJson);
            }
        });

        HttpServer replica2 = startServer("/blocks", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, genesisJson.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(genesisJson);
            }
        });

        HttpServer replica3 = startServer("/blocks", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, genesisJson.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(genesisJson);
            }
        });

        WebProperties props = buildProps(
                "http://127.0.0.1:" + slowCoordinator.getAddress().getPort(),
                "http://127.0.0.1:" + replica2.getAddress().getPort(),
                "http://127.0.0.1:" + replica3.getAddress().getPort()
        );
        BlockchainGatewayClient client = createClient(props);

        long start = System.currentTimeMillis();
        BlockchainGatewayClient.ChainReadResult result = client.readChainWithFailover();
        long elapsedMs = System.currentTimeMillis() - start;

        assertEquals("blockchain2", result.sourceNodeId());
        assertEquals(1, result.blocks().size());
        assertTrue(elapsedMs < 1500, "Failover deveria ser rápido, levou " + elapsedMs + "ms");

        List<NodeStatusDto> statuses = client.checkAllNodesStatus();
        assertEquals(3, statuses.size());
        assertFalse(statuses.get(0).online());
        assertTrue(statuses.get(1).online());
        assertTrue(statuses.get(2).online());

        client.shutdown();
    }

    @Test
    void shouldFailoverImmediatelyWhenCoordinatorRefusesConnection() throws Exception {
        byte[] genesisJson = objectMapper.writeValueAsBytes(List.of(Block.genesis()));

        HttpServer replica2 = startServer("/blocks", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, genesisJson.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(genesisJson);
            }
        });

        // Porta fechada simulando coordenador desligado (T10)
        WebProperties props = buildProps(
                "http://127.0.0.1:1",
                "http://127.0.0.1:" + replica2.getAddress().getPort(),
                "http://127.0.0.1:2"
        );
        BlockchainGatewayClient client = createClient(props);

        BlockchainGatewayClient.ChainReadResult result = client.readChainWithFailover();
        assertEquals("blockchain2", result.sourceNodeId());
        assertEquals(1, result.blocks().size());

        client.shutdown();
    }

    private HttpServer startServer(String path, com.sun.net.httpserver.HttpHandler handler) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(path, handler);
        server.start();
        servers.add(server);
        return server;
    }

    private WebProperties buildProps(String url1, String url2, String url3) {
        WebProperties props = new WebProperties();
        props.setCoordinatorUrl(url1);
        props.setReadTimeoutMs(1500);
        props.setWriteTimeoutMs(6000);
        props.setNodes(List.of(
                target("blockchain1", "COORDINATOR", url1),
                target("blockchain2", "REPLICA", url2),
                target("blockchain3", "REPLICA", url3)
        ));
        return props;
    }

    private WebProperties.NodeTarget target(String id, String role, String url) {
        WebProperties.NodeTarget node = new WebProperties.NodeTarget();
        node.setId(id);
        node.setRole(role);
        node.setUrl(url);
        return node;
    }

    private BlockchainGatewayClient createClient(WebProperties props) {
        SimpleClientHttpRequestFactory readFactory = new SimpleClientHttpRequestFactory();
        readFactory.setConnectTimeout(Duration.ofMillis(1000));
        readFactory.setReadTimeout(Duration.ofMillis(1500));
        RestClient readClient = RestClient.builder()
                .requestFactory(readFactory)
                .defaultHeader("Connection", "close")
                .build();

        SimpleClientHttpRequestFactory writeFactory = new SimpleClientHttpRequestFactory();
        writeFactory.setConnectTimeout(Duration.ofMillis(1500));
        writeFactory.setReadTimeout(Duration.ofMillis(6000));
        RestClient writeClient = RestClient.builder()
                .requestFactory(writeFactory)
                .defaultHeader("Connection", "close")
                .build();

        return new BlockchainGatewayClient(readClient, writeClient, props, objectMapper);
    }
}
