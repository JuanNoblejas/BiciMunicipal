package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Pruebas de la base común de bealquileres (fase B0): registro de peticiones,
 * autenticación contra beusu y respuesta controlada cuando beusu no responde.
 * En los tests beusu apunta a un puerto sin servidor (ver application.properties de test).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
public class TestBaseComun {

    @Autowired
    private MockMvc server;

    // RT-LOG-01 / RC-AUD-02: cada petición deja una línea con método, recurso y resultado.
    @Test
    void testRegistroDePeticiones(CapturedOutput output) throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/vehiculos/getVehiculos"))
                .andExpect(status().is(200));

        assertEquals(true, output.getOut().contains("PETICION GET /api/vehiculos/getVehiculos -> 200"));
    }

    // RC-SEC-02: sin token de sesión, una operación protegida se rechaza con 401.
    @Test
    void testOperacionProtegidaSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/asignarVehiculos")
                        .contentType("application/json")
                        .content("{\"municipio\":\"Ciudad Real\",\"cantidad\":1}"))
                .andExpect(status().is(401));
    }

    // RC-DISP-01 / DA-EXT-01: si beusu no responde, 502 controlado (no se queda colgado).
    // RC-SEC-05: el token no aparece en el registro de peticiones.
    @Test
    void testBeusuNoDisponible502(CapturedOutput output) throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/asignarVehiculos")
                        .header("sessionToken", "tokenSecretoDePrueba")
                        .contentType("application/json")
                        .content("{\"municipio\":\"Ciudad Real\",\"cantidad\":1}"))
                .andExpect(status().is(502));

        assertEquals(true, output.getOut().contains("PETICION POST /api/vehiculos/asignarVehiculos -> 502"));
        assertEquals(false, output.getOut().contains("tokenSecretoDePrueba"));
    }
}
