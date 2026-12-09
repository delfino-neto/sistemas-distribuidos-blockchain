package br.projetosd.node.controller;

import br.projetosd.common.model.Block;
import br.projetosd.node.service.BlockchainService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Endpoints internos usados na replicação e sincronização entre nós
@RestController
@RequestMapping("/internal")
public class InternalReplicationController {

    private final BlockchainService blockchainService;

    public InternalReplicationController(BlockchainService blockchainService) {
        this.blockchainService = blockchainService;
    }

    @PostMapping("/replicate")
    public ResponseEntity<Map<String, Object>> replicate(@RequestBody Block block) {
        boolean accepted = blockchainService.acceptReplicatedBlock(block);
        if (!accepted) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("accepted", false, "message", "Bloco inválido ou fora de sequência."));
        }
        return ResponseEntity.ok(Map.of("accepted", true, "index", block.index()));
    }

    @PostMapping("/sync")
    public BlockchainService.SyncStatus triggerSync() {
        return blockchainService.syncWithCoordinator();
    }
}
