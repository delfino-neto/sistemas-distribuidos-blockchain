package br.projetosd.node.repository;

import br.projetosd.common.model.Block;
import br.projetosd.node.config.NodeProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;

// Persiste e lê a blockchain em arquivo JSON com escrita atômica
@Repository
public class JsonChainRepository {

    private static final String CHAIN_FILE = "chain.json";
    private static final TypeReference<List<Block>> BLOCK_LIST_TYPE = new TypeReference<>() {};

    private final ObjectMapper objectMapper;
    private final Path chainPath;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public JsonChainRepository(NodeProperties properties, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.chainPath = Path.of(properties.getDataDir()).resolve(CHAIN_FILE);
    }

    @PostConstruct
    public void init() {
        lock.writeLock().lock();
        try {
            Files.createDirectories(chainPath.getParent());
            if (!Files.exists(chainPath)) {
                writeAtomically(List.of(Block.genesis()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao inicializar armazenamento da blockchain em " + chainPath, e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    // Lê direto do disco para refletir eventuais alterações manuais (T08)
    public List<Block> loadAll() {
        lock.readLock().lock();
        try {
            if (!Files.exists(chainPath)) {
                return List.of();
            }
            List<Block> blocks = objectMapper.readValue(chainPath.toFile(), BLOCK_LIST_TYPE);
            return new ArrayList<>(blocks);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao ler blockchain de " + chainPath, e);
        } finally {
            lock.readLock().unlock();
        }
    }

    public void saveAll(List<Block> blocks) {
        lock.writeLock().lock();
        try {
            Files.createDirectories(chainPath.getParent());
            writeAtomically(blocks);
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao salvar blockchain em " + chainPath, e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Path getChainPath() {
        return chainPath;
    }

    private void writeAtomically(List<Block> blocks) throws IOException {
        Path tempFile = chainPath.resolveSibling(CHAIN_FILE + ".tmp");
        objectMapper.writeValue(tempFile.toFile(), blocks);
        try {
            Files.move(tempFile, chainPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tempFile, chainPath, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
