package br.projetosd.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthShouldReturnServerIdHeaderAndBody() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Server-Id", "WEB-01"))
                .andExpect(jsonPath("$.serviceId").value("WEB-01"))
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void serverInfoShouldReturnServerMessage() throws Exception {
        mockMvc.perform(get("/api/server-info"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Server-Id", "WEB-01"))
                .andExpect(jsonPath("$.serverId").value("WEB-01"))
                .andExpect(jsonPath("$.message").value("Requisição atendida pelo servidor WEB-01"));
    }
}
