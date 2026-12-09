package br.projetosd.node.service;

import br.projetosd.common.crypto.BlockchainValidator;
import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.node.config.NodeProperties;
import br.projetosd.node.repository.JsonChainRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

// Gerencia operações da blockchain, replicação por maioria e recuperação de réplicas
@Service
public class BlockchainService {

    private static final Logger log = LoggerFactory.getLogger(BlockchainService.class);

    private final JsonChainRepository repository;
    private final NodeProperties properties;
    private final ReplicationClient replicationClient;
    private final ReentrantLock writeLock = new ReentrantLock(true);
    private final ExecutorService replicationExecutor = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "blockchain-replication-io");
        thread.setDaemon(true);
        return thread;
    });

    public BlockchainService(
            JsonChainRepository repository,
            NodeProperties properties,
            ReplicationClient replicationClient
    ) {
        this.repository = repository;
        this.properties = properties;
        this.replicationClient = replicationClient;
    }

    @PreDestroy
    public void shutdown() {
        replicationExecutor.shutdownNow();
    }

    public List<Block> getChain() {
        return repository.loadAll();
    }

    public ValidationResult validate() {
        List<Block> chain = repository.loadAll();
        return BlockchainValidator.validate(properties.getId(), chain);
    }

    // Cria e replica novo bloco em paralelo exigindo maioria (RD04/RD05)
    public Block appendBlock(BlockData data) {
        if (!properties.isCoordinator()) {
            throw new WriteNotAllowedException("Escrita permitida apenas no coordenador.");
        }
        validatePayload(data);

        writeLock.lock();
        try {
            List<Block> current = new ArrayList<>(repository.loadAll());
            if (current.isEmpty()) {
                current.add(Block.genesis());
            }

            Block last = current.get(current.size() - 1);
            Block candidate = Block.createNext(last, data);

            int acks = replicateToPeersInParallel(candidate);
            if (acks < properties.getMinReplicaAcks()) {
                throw new QuorumNotReachedException("Escrita bloqueada: sem quórum de maioria.");
            }

            current.add(candidate);
            repository.saveAll(current);
            log.info("Bloco {} confirmado por {} com {} réplica(s).",
                    candidate.index(), properties.getId(), acks);
            return candidate;
        } finally {
            writeLock.unlock();
        }
    }

    // Recebe e valida um bloco replicado pelo coordenador
    public boolean acceptReplicatedBlock(Block candidate) {
        if (candidate == null) {
            return false;
        }

        writeLock.lock();
        try {
            List<Block> current = new ArrayList<>(repository.loadAll());
            if (current.isEmpty()) {
                current.add(Block.genesis());
            }

            Block last = current.get(current.size() - 1);
            if (last.equals(candidate)) {
                return true;
            }

            if (!BlockchainValidator.isValidNextBlock(last, candidate)) {
                log.warn("Bloco {} rejeitado em {} (esperado índice {}).",
                        candidate.index(), properties.getId(), last.index() + 1);
                return false;
            }

            current.add(candidate);
            repository.saveAll(current);
            return true;
        } finally {
            writeLock.unlock();
        }
    }

    // Sincroniza réplica desatualizada a partir do coordenador (RD06)
    public SyncStatus syncWithCoordinator() {
        if (properties.isCoordinator()) {
            return new SyncStatus(false, true, "Nó coordenador.");
        }

        Optional<List<Block>> remoteOpt = replicationClient.fetchChain(properties.getCoordinatorUrl());
        if (remoteOpt.isEmpty()) {
            return new SyncStatus(false, false, "Coordenador indisponível.");
        }

        List<Block> remoteChain = remoteOpt.get();
        ValidationResult validation = BlockchainValidator.validate(properties.getId(), remoteChain);
        if (!validation.valid()) {
            log.warn("Cadeia do coordenador inválida: {}", validation.errors());
            return new SyncStatus(false, true, "Cadeia recebida inválida.");
        }

        writeLock.lock();
        try {
            List<Block> localChain = repository.loadAll();
            if (remoteChain.size() > localChain.size()) {
                repository.saveAll(remoteChain);
                log.info("Réplica {} sincronizada: {} -> {} blocos.",
                        properties.getId(), localChain.size(), remoteChain.size());
                return new SyncStatus(true, true, "Sincronizada (" + remoteChain.size() + " blocos).");
            }
            return new SyncStatus(false, true, "Já atualizada (" + localChain.size() + " blocos).");
        } finally {
            writeLock.unlock();
        }
    }

    public record SyncStatus(boolean updated, boolean coordinatorReached, String message) {
    }

    private int replicateToPeersInParallel(Block candidate) {
        List<String> peers = properties.getPeers();
        if (peers.isEmpty()) {
            return 0;
        }

        List<Future<Boolean>> futures = peers.stream()
                .map(peerUrl -> replicationExecutor.submit(
                        () -> replicationClient.replicateBlock(peerUrl, candidate)))
                .toList();

        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(1500, properties.getHttpTimeoutMs()));
        int acks = 0;
        for (Future<Boolean> future : futures) {
            try {
                long remainingMs = Math.max(1, TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime()));
                if (Boolean.TRUE.equals(future.get(remainingMs, TimeUnit.MILLISECONDS))) {
                    acks++;
                }
            } catch (Exception ex) {
                future.cancel(true);
            }
        }
        return acks;
    }

    private void validatePayload(BlockData data) {
        if (data == null
                || isBlank(data.operacao())
                || isBlank(data.imovelId())
                || isBlank(data.proprietario())) {
            throw new IllegalArgumentException("Campos obrigatórios ausentes.");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
