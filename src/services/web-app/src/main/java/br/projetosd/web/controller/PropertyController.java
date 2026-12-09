package br.projetosd.web.controller;

import br.projetosd.common.model.Block;
import br.projetosd.web.config.WebProperties;
import br.projetosd.web.dto.RegisterPropertyRequest;
import br.projetosd.web.dto.TransferPropertyRequest;
import br.projetosd.web.service.PropertyService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/imoveis")
public class PropertyController {

    private final PropertyService propertyService;
    private final WebProperties webProperties;

    public PropertyController(PropertyService propertyService, WebProperties webProperties) {
        this.propertyService = propertyService;
        this.webProperties = webProperties;
    }

    @GetMapping
    public Map<String, Object> listProperties() {
        PropertyService.PropertyListResult result = propertyService.listAll();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("sourceNodeId", result.sourceNodeId());
        body.put("total", result.properties().size());
        body.put("imoveis", result.properties());
        return body;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> registerProperty(@RequestBody RegisterPropertyRequest request) {
        Block created = propertyService.register(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("message", "Imóvel cadastrado.");
        body.put("block", created);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PostMapping("/{imovelId}/transferir")
    public ResponseEntity<Map<String, Object>> transferProperty(
            @PathVariable String imovelId,
            @RequestBody TransferPropertyRequest request
    ) {
        Block created = propertyService.transfer(imovelId, request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("message", "Propriedade transferida.");
        body.put("block", created);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/{imovelId}/historico")
    public Map<String, Object> getHistory(@PathVariable String imovelId) {
        PropertyService.PropertyHistoryResult result = propertyService.getHistory(imovelId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("serverId", webProperties.getServerId());
        body.put("sourceNodeId", result.sourceNodeId());
        body.put("imovelId", result.imovelId());
        body.put("endereco", result.endereco());
        body.put("proprietarioAtual", result.proprietarioAtual());
        body.put("historico", result.historico());
        return body;
    }
}
