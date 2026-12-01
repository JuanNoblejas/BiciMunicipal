package edu.uclm.esi.tysweb.bealquileres.http;

import org.junit.jupiter.api.Test; 
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TestRegisterClase {
    @Autowired
    private MockMvc server;

    @Test
    void testCrearVehiculos() throws Exception {
        server.perform(post("/api/vehiculos/createVehicles")
                        .contentType("application/json")
                        .content("1"))
                .andExpect(status().isOk());
    }
}