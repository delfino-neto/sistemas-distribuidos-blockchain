package br.projetosd.node.controller;

import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.node.service.BlockchainService;
import br.projetosd.node.service.QuorumNotReachedException;
import br.projetosd.node.service.WriteNotAllowedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class BlockchainController {

    private final BlockchainService blockchainService;

    public BlockchainController(BlockchainService blockchainService) {
        this.blockchainService = blockchainService;
    }

    @GetMapping("/blocks")
    public List<Block> getBlocks() {
        return blockchainService.getChain();
    }

    @GetMapping("/validate")
    public ValidationResult validate() {
        return blockchainService.validate();
    }

    @PostMapping("/blocks")
    public ResponseEntity<Block> addBlock(@RequestBody BlockData data) {
        Block created = blockchainService.appendBlock(data);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(WriteNotAllowedException.class)
    public ResponseEntity<Map<String, String>> handleWriteNotAllowed(WriteNotAllowedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(QuorumNotReachedException.class)
    public ResponseEntity<Map<String, String>> handleQuorumNotReached(QuorumNotReachedException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message", ex.getMessage()));
    }
}
