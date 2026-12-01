package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;

/**
 * Caso de uso Ubicar estación: escenarios que no necesitan beusu.
 * (Los escenarios con un empleado real se prueban arrancando beusu.)
 */
@SpringBootTest
@AutoConfigureMockMvc
public class TestEstaciones {

    @Autowired
    private MockMvc server;

    @Autowired
    private EstacionDao estacionDao;

    // Sin token de sesión no se puede crear una estación (RC-SEC-02).
    @Test
    void testCrearSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/estaciones/crear")
                        .contentType("application/json")
                        .content("{\"idPuntoDeInteres\":\"x\",\"capacidad\":10}"))
                .andExpect(status().is(401));
        assertEquals(0, this.estacionDao.count());
    }

    @Test
    void testBuscarPuntosSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/estaciones/buscarPuntos").param("calle", "Toledo"))
                .andExpect(status().is(401));
    }

    @Test
    void testGetEstacionesSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/estaciones/getEstaciones"))
                .andExpect(status().is(401));
    }
}
