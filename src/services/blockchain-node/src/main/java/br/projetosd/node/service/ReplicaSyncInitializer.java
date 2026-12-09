package br.projetosd.node.service;

import br.projetosd.node.config.NodeProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

// Executa sincronização inicial quando uma réplica sobe ou retorna de indisponibilidade (RD06)
@Component
public class ReplicaSyncInitializer {

    private static final Logger log = LoggerFactory.getLogger(ReplicaSyncInitializer.class);
    private static final int MAX_ATTEMPTS = 10;
    private static final long RETRY_DELAY_MS = 2000;

    private final NodeProperties properties;
    private final BlockchainService blockchainService;

    public ReplicaSyncInitializer(NodeProperties properties, BlockchainService blockchainService) {
        this.properties = properties;
        this.blockchainService = blockchainService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (properties.isCoordinator() || !properties.isSyncOnStartup()) {
            return;
        }

        Thread syncThread = new Thread(this::syncWithRetries, "replica-startup-sync");
        syncThread.setDaemon(true);
        syncThread.start();
    }

    private void syncWithRetries() {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            BlockchainService.SyncStatus status = blockchainService.syncWithCoordinator();
            if (status.coordinatorReached()) {
                log.info("Sincronização inicial concluída ({}): {}", properties.getId(), status.message());
                return;
            }
            log.warn("Tentativa {}/{} de sincronização falhou em {}: {}",
                    attempt, MAX_ATTEMPTS, properties.getId(), status.message());
            try {
                Thread.sleep(RETRY_DELAY_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
