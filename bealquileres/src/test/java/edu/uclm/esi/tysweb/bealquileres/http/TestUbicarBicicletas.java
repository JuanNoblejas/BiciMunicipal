package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * Caso de uso Ubicar bicicletas: partes que no necesitan beusu.
 */
@SpringBootTest
@AutoConfigureMockMvc
public class TestUbicarBicicletas {

    @Autowired
    private MockMvc server;
    @Autowired
    private VehiculoDao vehiculoDao;
    @Autowired
    private MunicipioDao municipioDao;
    @Autowired
    private FeatureDao featureDao;
    @Autowired
    private EstacionDao estacionDao;

    @Test
    void testUbicarSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/ubicarVehiculos")
                        .contentType("application/json")
                        .content("{\"idEstacion\":1,\"idsVehiculos\":[1]}"))
                .andExpect(status().is(401));
    }

    // Gestionar bicicleta sin token de sesión.
    @Test
    void testGestionarSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.put("/api/vehiculos/gestionarVehiculo/1")
                        .contentType("application/json")
                        .content("{\"activo\":false,\"observacion\":\"pinchada\"}"))
                .andExpect(status().is(401));
    }

    @Test
    void testMisVehiculosSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/vehiculos/getMisVehiculos"))
                .andExpect(status().is(401));
    }

    // Consultas que usa el caso de uso: bicicletas de una estación (para la
    // capacidad, RN-EST-03) y bicicletas asignadas al municipio (sin prerreserva).
    @Test
    void testConsultasDelCasoDeUso() {
        Municipio m = new Municipio();
        m.setName("Municipio de test ubicar");
        m = this.municipioDao.save(m);

        Feature f = new Feature();
        f.setMunicipio(m);
        f.setName("CALLE TEST");
        f.setNumber("1");
        f = this.featureDao.save(f);

        Estacion e = new Estacion();
        e.setFeature(f);
        e.setMunicipio(m);
        e.setCapacidad(2);
        e = this.estacionDao.save(e);

        Vehiculo enEstacion = this.crearBici(m, null, e);
        this.crearBici(m, null, null);                      // asignada, sin estación
        this.crearBici(m, LocalDateTime.now(), null);       // prerreservada: no cuenta

        assertEquals(1, this.vehiculoDao.countByEstacion(e));
        assertEquals(2, this.vehiculoDao.findByMunicipioAndHoraPrerreservaIsNullOrderById(m).size());
        assertEquals(enEstacion.getId(),
                this.vehiculoDao.findByMunicipioAndHoraPrerreservaIsNullOrderById(m).get(0).getId());
    }

    private Vehiculo crearBici(Municipio municipio, LocalDateTime horaPrerreserva, Estacion estacion) {
        Vehiculo v = new Vehiculo();
        v.setMunicipio(municipio);
        v.setHoraPrerreserva(horaPrerreserva);
        v.setEstacion(estacion);
        return this.vehiculoDao.save(v);
    }
}
