package br.projetosd.web.service;

import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.common.model.OperationType;
import br.projetosd.web.client.BlockchainGatewayClient;
import br.projetosd.web.dto.OwnershipHistoryItemDto;
import br.projetosd.web.dto.PropertySummaryDto;
import br.projetosd.web.dto.RegisterPropertyRequest;
import br.projetosd.web.dto.TransferPropertyRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Regras de negócio de imóveis derivadas diretamente da blockchain (stateless - RD08)
@Service
public class PropertyService {

    private final BlockchainGatewayClient gateway;

    public PropertyService(BlockchainGatewayClient gateway) {
        this.gateway = gateway;
    }

    // Cadastra novo imóvel garantindo identificador único (RF01)
    public Block register(RegisterPropertyRequest request) {
        if (request == null
                || isBlank(request.imovelId())
                || isBlank(request.endereco())
                || isBlank(request.proprietario())) {
            throw new IllegalArgumentException("Informe identificador, endereço e proprietário do imóvel.");
        }

        String imovelId = request.imovelId().trim();
        String endereco = request.endereco().trim();
        String proprietario = request.proprietario().trim();

        List<Block> chain = gateway.readChainFromCoordinator();
        Map<String, PropertySummaryDto> currentProperties = buildPropertyIndex(chain);
        if (currentProperties.containsKey(normalizeKey(imovelId))) {
            throw new PropertyConflictException("Imóvel já cadastrado: " + imovelId);
        }

        BlockData data = new BlockData(OperationType.CADASTRO.name(), imovelId, endereco, proprietario);
        return gateway.writeBlock(data);
    }

    // Lista todos os imóveis com seus proprietários atuais (RF02)
    public PropertyListResult listAll() {
        BlockchainGatewayClient.ChainReadResult read = gateway.readChainWithFailover();
        List<PropertySummaryDto> properties = new ArrayList<>(buildPropertyIndex(read.blocks()).values());
        return new PropertyListResult(read.sourceNodeId(), properties);
    }

    // Transfere propriedade de um imóvel existente gerando novo bloco (RF03)
    public Block transfer(String imovelId, TransferPropertyRequest request) {
        if (isBlank(imovelId) || request == null || isBlank(request.novoProprietario())) {
            throw new IllegalArgumentException("Informe o identificador do imóvel e o novo proprietário.");
        }

        String novoProprietario = request.novoProprietario().trim();
        List<Block> chain = gateway.readChainFromCoordinator();
        PropertySummaryDto existing = buildPropertyIndex(chain).get(normalizeKey(imovelId));
        if (existing == null) {
            throw new PropertyNotFoundException("Imóvel não encontrado: " + imovelId);
        }
        if (existing.proprietarioAtual().equalsIgnoreCase(novoProprietario)) {
            throw new IllegalArgumentException("Novo proprietário igual ao atual.");
        }

        BlockData data = new BlockData(
                OperationType.TRANSFERENCIA.name(),
                existing.imovelId(),
                existing.endereco(),
                novoProprietario
        );
        return gateway.writeBlock(data);
    }

    // Consulta histórico completo de proprietários de um imóvel (RF04)
    public PropertyHistoryResult getHistory(String imovelId) {
        if (isBlank(imovelId)) {
            throw new IllegalArgumentException("Informe o identificador do imóvel.");
        }

        String targetKey = normalizeKey(imovelId);
        BlockchainGatewayClient.ChainReadResult read = gateway.readChainWithFailover();

        List<OwnershipHistoryItemDto> items = new ArrayList<>();
        String canonicalId = imovelId.trim();
        String endereco = null;
        String proprietarioAtual = null;

        for (Block block : read.blocks()) {
            BlockData data = block.data();
            if (data == null || OperationType.GENESIS.name().equalsIgnoreCase(data.operacao())) {
                continue;
            }
            if (data.imovelId() != null && normalizeKey(data.imovelId()).equals(targetKey)) {
                canonicalId = data.imovelId();
                if (!isBlank(data.endereco())) {
                    endereco = data.endereco();
                }
                proprietarioAtual = data.proprietario();
                items.add(new OwnershipHistoryItemDto(
                        block.index(),
                        block.timestamp(),
                        data.operacao(),
                        data.proprietario(),
                        data.endereco(),
                        block.hash()
                ));
            }
        }

        if (items.isEmpty()) {
            throw new PropertyNotFoundException("Nenhum histórico encontrado para o imóvel: " + imovelId);
        }

        return new PropertyHistoryResult(read.sourceNodeId(), canonicalId, endereco, proprietarioAtual, items);
    }

    public record PropertyListResult(String sourceNodeId, List<PropertySummaryDto> properties) {
    }

    public record PropertyHistoryResult(
            String sourceNodeId,
            String imovelId,
            String endereco,
            String proprietarioAtual,
            List<OwnershipHistoryItemDto> historico
    ) {
    }

    private Map<String, PropertySummaryDto> buildPropertyIndex(List<Block> blocks) {
        Map<String, PropertySummaryDto> map = new LinkedHashMap<>();
        for (Block block : blocks) {
            BlockData data = block.data();
            if (data == null || OperationType.GENESIS.name().equalsIgnoreCase(data.operacao())) {
                continue;
            }
            if (isBlank(data.imovelId())) {
                continue;
            }

            String key = normalizeKey(data.imovelId());
            if (OperationType.CADASTRO.name().equalsIgnoreCase(data.operacao())) {
                map.put(key, new PropertySummaryDto(
                        data.imovelId(),
                        data.endereco(),
                        data.proprietario(),
                        block.timestamp(),
                        block.timestamp(),
                        0
                ));
            } else if (OperationType.TRANSFERENCIA.name().equalsIgnoreCase(data.operacao())) {
                PropertySummaryDto current = map.get(key);
                if (current != null) {
                    String endereco = !isBlank(data.endereco()) ? data.endereco() : current.endereco();
                    map.put(key, new PropertySummaryDto(
                            current.imovelId(),
                            endereco,
                            data.proprietario(),
                            current.dataCadastro(),
                            block.timestamp(),
                            current.totalTransferencias() + 1
                    ));
                }
            }
        }
        return map;
    }

    private String normalizeKey(String id) {
        return id.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
