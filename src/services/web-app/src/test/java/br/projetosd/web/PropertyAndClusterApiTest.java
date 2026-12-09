package br.projetosd.web;

import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.common.model.OperationType;
import br.projetosd.web.client.BlockchainGatewayClient;
import br.projetosd.web.dto.NodeStatusDto;
import br.projetosd.web.dto.NodeValidationEntryDto;
import br.projetosd.web.service.BlockchainUnavailableException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PropertyAndClusterApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BlockchainGatewayClient gatewayClient;

    @Test
    void shouldRegisterTransferListAndReturnPropertyHistory() throws Exception {
        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, new BlockData(
                OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria Silva"
        ));
        Block b2 = Block.createNext(b1, new BlockData(
                OperationType.TRANSFERENCIA.name(), "IMV001", "Rua A, 100", "João Souza"
        ));

        // Cadastro (RF01)
        when(gatewayClient.readChainFromCoordinator()).thenReturn(List.of(b0));
        when(gatewayClient.writeBlock(any(BlockData.class))).thenReturn(b1);

        mockMvc.perform(post("/api/imoveis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "imovelId", "IMV001",
                                "endereco", "Rua A, 100",
                                "proprietario", "Maria Silva"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Server-Id", "WEB-01"))
                .andExpect(jsonPath("$.block.index").value(1));

        // Cadastro duplicado deve falhar com 409
        when(gatewayClient.readChainFromCoordinator()).thenReturn(List.of(b0, b1));
        mockMvc.perform(post("/api/imoveis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "imovelId", "IMV001",
                                "endereco", "Rua A, 100",
                                "proprietario", "Outro"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(header().string("X-Server-Id", "WEB-01"));

        // Transferência (RF03)
        when(gatewayClient.writeBlock(any(BlockData.class))).thenReturn(b2);
        mockMvc.perform(post("/api/imoveis/IMV001/transferir")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("novoProprietario", "João Souza"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.block.data.operacao").value("TRANSFERENCIA"))
                .andExpect(jsonPath("$.block.data.proprietario").value("João Souza"));

        // Listagem com proprietário atual via failover (RF02)
        when(gatewayClient.readChainWithFailover())
                .thenReturn(new BlockchainGatewayClient.ChainReadResult("blockchain2", List.of(b0, b1, b2)));

        mockMvc.perform(get("/api/imoveis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceNodeId").value("blockchain2"))
                .andExpect(jsonPath("$.imoveis", hasSize(1)))
                .andExpect(jsonPath("$.imoveis[0].proprietarioAtual").value("João Souza"))
                .andExpect(jsonPath("$.imoveis[0].totalTransferencias").value(1));

        // Histórico preservado (RF04)
        mockMvc.perform(get("/api/imoveis/IMV001/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proprietarioAtual").value("João Souza"))
                .andExpect(jsonPath("$.historico", hasSize(2)))
                .andExpect(jsonPath("$.historico[0].proprietario").value("Maria Silva"))
                .andExpect(jsonPath("$.historico[1].proprietario").value("João Souza"));
    }

    @Test
    void shouldReturnClusterStatusAndDetectTamperedNode() throws Exception {
        // Simula coordenador offline (T10): leitura disponível, escrita bloqueada
        when(gatewayClient.checkAllNodesStatus()).thenReturn(List.of(
                new NodeStatusDto("blockchain1", "COORDINATOR", false, null, "Indisponível"),
                new NodeStatusDto("blockchain2", "REPLICA", true, 3, "Disponível"),
                new NodeStatusDto("blockchain3", "REPLICA", true, 3, "Disponível")
        ));

        mockMvc.perform(get("/api/nodes/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.onlineCount").value(2))
                .andExpect(jsonPath("$.readAvailable").value(true))
                .andExpect(jsonPath("$.writeAvailable").value(false));

        // Simula T08: nó 2 adulterado
        when(gatewayClient.validateAllNodes()).thenReturn(List.of(
                NodeValidationEntryDto.fromValidation("COORDINATOR", new ValidationResult("blockchain1", true, 3, List.of())),
                NodeValidationEntryDto.fromValidation("REPLICA", new ValidationResult("blockchain2", false, 3, List.of("Bloco 1: hash inválido"))),
                NodeValidationEntryDto.fromValidation("REPLICA", new ValidationResult("blockchain3", true, 3, List.of()))
        ));

        mockMvc.perform(get("/api/blockchain/validar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallValid").value(false))
                .andExpect(jsonPath("$.nodes[1].valid").value(false));
    }

    @Test
    void shouldReturn503WhenCoordinatorUnavailableOnWrite() throws Exception {
        when(gatewayClient.readChainFromCoordinator())
                .thenThrow(new BlockchainUnavailableException("Escrita bloqueada: coordenador indisponível."));

        mockMvc.perform(post("/api/imoveis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "imovelId", "IMV002",
                                "endereco", "Rua B, 200",
                                "proprietario", "Ana"
                        ))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("X-Server-Id", "WEB-01"))
                .andExpect(jsonPath("$.message").value("Escrita bloqueada: coordenador indisponível."));
    }
}
