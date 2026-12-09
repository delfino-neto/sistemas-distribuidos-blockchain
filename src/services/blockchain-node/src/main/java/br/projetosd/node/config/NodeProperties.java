package br.projetosd.node.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

// Configurações do nó carregadas via variáveis de ambiente
@ConfigurationProperties(prefix = "blockchain.node")
public class NodeProperties {

    private String id = "blockchain1";
    private String role = "COORDINATOR";
    private String coordinatorUrl = "http://blockchain1:8081";
    private List<String> peers = new ArrayList<>();
    private String dataDir = "/data/blockchain";
    private int minReplicaAcks = 1;
    private int httpTimeoutMs = 1500;
    private boolean syncOnStartup = true;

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

    public boolean isCoordinator() {
        return "COORDINATOR".equalsIgnoreCase(role);
    }

    public String getCoordinatorUrl() {
        return coordinatorUrl;
    }

    public void setCoordinatorUrl(String coordinatorUrl) {
        this.coordinatorUrl = coordinatorUrl;
    }

    public List<String> getPeers() {
        return peers;
    }

    public void setPeers(List<String> peers) {
        this.peers = peers != null
                ? peers.stream().filter(p -> p != null && !p.isBlank()).toList()
                : new ArrayList<>();
    }

    public String getDataDir() {
        return dataDir;
    }

    public void setDataDir(String dataDir) {
        this.dataDir = dataDir;
    }

    public int getMinReplicaAcks() {
        return minReplicaAcks;
    }

    public void setMinReplicaAcks(int minReplicaAcks) {
        this.minReplicaAcks = minReplicaAcks;
    }

    public int getHttpTimeoutMs() {
        return httpTimeoutMs;
    }

    public void setHttpTimeoutMs(int httpTimeoutMs) {
        this.httpTimeoutMs = httpTimeoutMs;
    }

    public boolean isSyncOnStartup() {
        return syncOnStartup;
    }

    public void setSyncOnStartup(boolean syncOnStartup) {
        this.syncOnStartup = syncOnStartup;
    }
}
