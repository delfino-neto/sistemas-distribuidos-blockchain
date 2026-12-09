package br.projetosd.node;

import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.common.model.OperationType;
import br.projetosd.node.config.NodeProperties;
import br.projetosd.node.repository.JsonChainRepository;
import br.projetosd.node.service.BlockchainService;
import br.projetosd.node.service.QuorumNotReachedException;
import br.projetosd.node.service.ReplicationClient;
import br.projetosd.node.service.WriteNotAllowedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReplicationAndRecoveryTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void coordinatorShouldConfirmWriteWhenAtLeastOneReplicaAcks(@TempDir Path dir) {
        NodeProperties props = coordinatorProps(dir);
        JsonChainRepository repo = initRepo(props);
        ReplicationClient client = mock(ReplicationClient.class);

        // Simula T05: blockchain2 offline, blockchain3 confirma
        when(client.replicateBlock(eq("http://blockchain2:8081"), any(Block.class))).thenReturn(false);
        when(client.replicateBlock(eq("http://blockchain3:8081"), any(Block.class))).thenReturn(true);

        BlockchainService service = new BlockchainService(repo, props, client);
        Block created = service.appendBlock(sampleCadastro("IMV001"));

        assertEquals(1, created.index());
        assertEquals(2, service.getChain().size());
        assertTrue(service.validate().valid());
    }

    @Test
    void coordinatorShouldBlockWriteAndNotPersistWhenNoReplicaAcks(@TempDir Path dir) {
        NodeProperties props = coordinatorProps(dir);
        JsonChainRepository repo = initRepo(props);
        ReplicationClient client = mock(ReplicationClient.class);

        // Simula T06: nenhuma réplica disponível (apenas 1 de 3 nós)
        when(client.replicateBlock(any(), any(Block.class))).thenReturn(false);

        BlockchainService service = new BlockchainService(repo, props, client);

        assertThrows(QuorumNotReachedException.class, () -> service.appendBlock(sampleCadastro("IMV001")));
        // Bloco não confirmado não pode ser persistido
        assertEquals(1, service.getChain().size());
    }

    @Test
    void replicaShouldRejectDirectWritesAndAcceptValidReplicatedBlocks(@TempDir Path dir) {
        NodeProperties props = replicaProps(dir, "blockchain2");
        JsonChainRepository repo = initRepo(props);
        ReplicationClient client = mock(ReplicationClient.class);

        BlockchainService replica = new BlockchainService(repo, props, client);

        // Escrita direta em réplica bloqueada (RD04/T10)
        assertThrows(WriteNotAllowedException.class, () -> replica.appendBlock(sampleCadastro("IMV001")));

        // Bloco válido replicado pelo coordenador é aceito
        Block validBlock = Block.createNext(Block.genesis(), sampleCadastro("IMV001"));
        assertTrue(replica.acceptReplicatedBlock(validBlock));
        assertEquals(2, replica.getChain().size());

        // Bloco adulterado é rejeitado
        Block invalidBlock = new Block(2, validBlock.timestamp(), sampleCadastro("IMV002"), validBlock.hash(), "hash_falso");
        assertFalse(replica.acceptReplicatedBlock(invalidBlock));
        assertEquals(2, replica.getChain().size());
    }

    @Test
    void outdatedReplicaShouldRecoverFullValidChainFromCoordinator(@TempDir Path dir) {
        NodeProperties props = replicaProps(dir, "blockchain2");
        JsonChainRepository repo = initRepo(props);
        ReplicationClient client = mock(ReplicationClient.class);

        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, sampleCadastro("IMV001"));
        Block b2 = Block.createNext(b1, new BlockData(
                OperationType.TRANSFERENCIA.name(), "IMV001", "Rua A, 100", "João Souza"
        ));

        when(client.fetchChain("http://blockchain1:8081")).thenReturn(Optional.of(List.of(b0, b1, b2)));

        BlockchainService replica = new BlockchainService(repo, props, client);
        assertEquals(1, replica.getChain().size());

        // Simula T07: réplica retorna e sincroniza com o coordenador
        BlockchainService.SyncStatus status = replica.syncWithCoordinator();

        assertTrue(status.updated());
        assertTrue(status.coordinatorReached());
        assertEquals(3, replica.getChain().size());
        assertTrue(replica.validate().valid());
    }

    @Test
    void replicaShouldRejectCorruptedChainDuringSync(@TempDir Path dir) {
        NodeProperties props = replicaProps(dir, "blockchain2");
        JsonChainRepository repo = initRepo(props);
        ReplicationClient client = mock(ReplicationClient.class);

        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, sampleCadastro("IMV001"));
        Block tampered = new Block(1, b1.timestamp(), sampleCadastro("IMV999"), b1.previousHash(), b1.hash());

        when(client.fetchChain("http://blockchain1:8081")).thenReturn(Optional.of(List.of(b0, tampered)));

        BlockchainService replica = new BlockchainService(repo, props, client);
        BlockchainService.SyncStatus status = replica.syncWithCoordinator();

        assertFalse(status.updated());
        assertEquals(1, replica.getChain().size());
    }

    private NodeProperties coordinatorProps(Path dir) {
        NodeProperties props = new NodeProperties();
        props.setId("blockchain1");
        props.setRole("COORDINATOR");
        props.setPeers(List.of("http://blockchain2:8081", "http://blockchain3:8081"));
        props.setDataDir(dir.toString());
        props.setMinReplicaAcks(1);
        return props;
    }

    private NodeProperties replicaProps(Path dir, String id) {
        NodeProperties props = new NodeProperties();
        props.setId(id);
        props.setRole("REPLICA");
        props.setCoordinatorUrl("http://blockchain1:8081");
        props.setDataDir(dir.toString());
        return props;
    }

    private JsonChainRepository initRepo(NodeProperties props) {
        JsonChainRepository repo = new JsonChainRepository(props, objectMapper);
        repo.init();
        return repo;
    }

    private BlockData sampleCadastro(String imovelId) {
        return new BlockData(OperationType.CADASTRO.name(), imovelId, "Rua A, 100", "Maria Silva");
    }
}
