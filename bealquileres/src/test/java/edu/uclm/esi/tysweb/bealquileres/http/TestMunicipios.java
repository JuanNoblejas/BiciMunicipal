package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;

/**
 * Caso de uso Especificar municipio: escenarios que no necesitan beusu.
 * (La carga real con beusu, idee.es y MySQL se prueba arrancando los servicios.)
 */
@SpringBootTest
@AutoConfigureMockMvc
public class TestMunicipios {

    @Autowired
    private MockMvc server;

    @Autowired
    private MunicipioDao municipioDao;

    @Autowired
    private FeatureDao featureDao;

    // Escenario alternativo 1: sin token de sesión -> 401 y no se guarda nada.
    @Test
    void testLoadSinToken401() throws Exception {
        long municipiosAntes = this.municipioDao.count();
        long featuresAntes = this.featureDao.count();

        this.server.perform(MockMvcRequestBuilders.post("/api/municipios/load"))
                .andExpect(status().is(401));

        // No se ha guardado nada nuevo.
        assertEquals(municipiosAntes, this.municipioDao.count());
        assertEquals(featuresAntes, this.featureDao.count());
    }

    @Test
    void testGetMunicipioSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/municipios/getMunicipio"))
                .andExpect(status().is(401));
    }

    // Si beusu no responde no se puede saber quién es el empleado: 502 y nada guardado.
    @Test
    void testLoadBeusuNoDisponible502() throws Exception {
        long municipiosAntes = this.municipioDao.count();

        this.server.perform(MockMvcRequestBuilders.post("/api/municipios/load")
                        .header("sessionToken", "cualquiera"))
                .andExpect(status().is(502));

        assertEquals(municipiosAntes, this.municipioDao.count());
    }
}
