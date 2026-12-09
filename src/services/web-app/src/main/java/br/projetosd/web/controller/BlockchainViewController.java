package br.projetosd.web.controller;

import br.projetosd.web.client.BlockchainGatewayClient;
import br.projetosd.web.config.WebProperties;
import br.projetosd.web.dto.NodeStatusDto;
import br.projetosd.web.dto.NodeValidationEntryDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Endpoints de visualização da blockchain, verificação de integridade e monitoramento dos nós
@RestController
@RequestMapping("/api")
public class BlockchainViewController {

    private final BlockchainGatewayClient gateway;
    private final WebProperties webProperties;

    public BlockchainViewController(BlockchainGatewayClient gateway, WebProperties webProperties) {
        this.gateway = gateway;
        this.webProperties = webProperties;
    }

    @GetMapping("/blockchain")
    public Map<String, Object> getBlockchain(@RequestParam(required = false) String nodeId) {
        BlockchainGatewayClient.ChainReadResult read = (nodeId != null && !nodeId.isBlank())
                ? gateway.readChainFromNode(nodeId)
                : gateway.readChainWithFailover();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("sourceNodeId", read.sourceNodeId());
        body.put("totalBlocks", read.blocks().size());
        body.put("blocks", read.blocks());
        return body;
    }

    @GetMapping("/blockchain/validar")
    public Map<String, Object> validateCluster() {
        List<NodeValidationEntryDto> nodes = gateway.validateAllNodes();
        long onlineCount = nodes.stream().filter(NodeValidationEntryDto::online).count();
        boolean overallValid = onlineCount > 0 && nodes.stream()
                .filter(NodeValidationEntryDto::online)
                .allMatch(NodeValidationEntryDto::valid);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("overallValid", overallValid);
        body.put("onlineNodes", onlineCount);
        body.put("nodes", nodes);
        return body;
    }

    @GetMapping("/nodes/status")
    public Map<String, Object> getNodesStatus() {
        List<NodeStatusDto> nodes = gateway.checkAllNodesStatus();
        long onlineCount = nodes.stream().filter(NodeStatusDto::online).count();
        boolean coordinatorOnline = nodes.stream()
                .anyMatch(n -> "COORDINATOR".equalsIgnoreCase(n.role()) && n.online());
        long replicasOnline = nodes.stream()
                .filter(n -> !"COORDINATOR".equalsIgnoreCase(n.role()) && n.online())
                .count();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("onlineCount", onlineCount);
        body.put("totalCount", nodes.size());
        body.put("readAvailable", onlineCount > 0);
        body.put("writeAvailable", coordinatorOnline && replicasOnline >= 1);
        body.put("nodes", nodes);
        return body;
    }
}
