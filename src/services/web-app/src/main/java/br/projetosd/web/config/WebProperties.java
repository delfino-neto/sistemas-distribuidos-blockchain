package br.projetosd.web.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

// Configurações da instância web e endereços dos nós da blockchain
@ConfigurationProperties(prefix = "app.web")
public class WebProperties {

    private String serverId = "WEB-01";
    private String coordinatorUrl = "http://blockchain1:8081";
    private int readTimeoutMs = 1500;
    private int writeTimeoutMs = 6000;
    private List<NodeTarget> nodes = new ArrayList<>();

    public String getServerId() {
        return serverId;
    }

    public void setServerId(String serverId) {
        this.serverId = serverId;
    }

    public String getCoordinatorUrl() {
        return coordinatorUrl;
    }

    public void setCoordinatorUrl(String coordinatorUrl) {
        this.coordinatorUrl = coordinatorUrl;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public int getWriteTimeoutMs() {
        return writeTimeoutMs;
    }

    public void setWriteTimeoutMs(int writeTimeoutMs) {
        this.writeTimeoutMs = writeTimeoutMs;
    }

    public List<NodeTarget> getNodes() {
        return nodes;
    }

    public void setNodes(List<NodeTarget> nodes) {
        this.nodes = nodes != null ? nodes : new ArrayList<>();
    }

    public static class NodeTarget {
        private String id;
        private String role;
        private String url;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }
    }
}
