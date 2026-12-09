package br.projetosd.node;

import br.projetosd.common.model.BlockData;
import br.projetosd.common.model.OperationType;
import br.projetosd.node.repository.JsonChainRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BlockchainNodeTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("blockchain.node.data-dir", () -> tempDir.toString());
        registry.add("blockchain.node.min-replica-acks", () -> "0");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JsonChainRepository repository;

    @Test
    void shouldInitializeGenesisAppendBlockPersistAndDetectTampering() throws Exception {
        // Inicia apenas com bloco gênese válido
        mockMvc.perform(get("/blocks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].index").value(0));

        mockMvc.perform(get("/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalBlocks").value(1));

        // Adiciona novo bloco e valida encadeamento
        BlockData cadastro = new BlockData(
                OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria Silva"
        );
        mockMvc.perform(post("/blocks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cadastro)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.index").value(1))
                .andExpect(jsonPath("$.data.imovelId").value("IMV001"));

        mockMvc.perform(get("/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.totalBlocks").value(2));

        // Simula adulteração manual no arquivo JSON (T08)
        Path chainFile = repository.getChainPath();
        String originalJson = Files.readString(chainFile);
        String tamperedJson = originalJson.replace("Maria Silva", "Carlos Adulterado");
        Files.writeString(chainFile, tamperedJson);

        mockMvc.perform(get("/validate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.errors[0]").exists());
    }
}
