package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.model.Compra;
import edu.uclm.esi.tysweb.bealquileres.model.EstadoCompra;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * Caso de uso Comprar bicicletas: partes que no necesitan beusu
 * (precio, bicicletas libres y confirmación protegida entre backends).
 */
@SpringBootTest
@AutoConfigureMockMvc
public class TestCompras {

    @Autowired
    private MockMvc server;
    @Autowired
    private VehiculoDao vehiculoDao;
    @Autowired
    private CompraDao compraDao;
    @Autowired
    private MunicipioDao municipioDao;

    private Municipio municipio;

    @BeforeEach
    void preparar() {
        this.vehiculoDao.deleteAll();
        this.compraDao.deleteAll();
        this.municipioDao.deleteAll();
        Municipio m = new Municipio();
        m.setName("Ciudad Real");
        this.municipio = this.municipioDao.save(m);
    }

    // RN-COM-04: cada bicicleta cuesta 1200 euros.
    @Test
    void testPrecio() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/api/vehiculos/getPrecio"))
                .andExpect(status().is(200))
                .andExpect(content().string("1200"));
    }

    @Test
    void testAsignarSinToken401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/asignarVehiculos")
                        .contentType("application/json").content("{\"cantidad\":1}"))
                .andExpect(status().is(401));
    }

    // RN-COM-01 y RN-COM-02: son libres las bicicletas sin municipio y las de
    // prerreservas caducadas; no lo son las prerreservadas vigentes ni las asignadas.
    @Test
    void testBicicletasLibres() {
        LocalDateTime ahora = LocalDateTime.now();
        this.crearBici(null, null, null);                          // libre
        this.crearBici(this.municipio, ahora.minusMinutes(5), null);  // prerreserva vigente
        this.crearBici(this.municipio, ahora.minusMinutes(45), null); // prerreserva caducada
        this.crearBici(this.municipio, null, null);                // asignada definitivamente

        List<Vehiculo> libres = this.vehiculoDao.findLibres(ahora.minusMinutes(30));
        assertEquals(2, libres.size());
    }

    // Anexo 11.3: sin la clave compartida nadie puede confirmar una compra.
    @Test
    void testConfirmarSinClave403() throws Exception {
        Compra compra = this.crearCompraConBicis(2);

        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/confirmarCompra/" + compra.getId()))
                .andExpect(status().is(403));
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/confirmarCompra/" + compra.getId())
                        .header("Authorization", "Bearer clave-falsa"))
                .andExpect(status().is(403));

        assertEquals(EstadoCompra.PRERRESERVADA, this.compraDao.findById(compra.getId()).get().getEstado());
    }

    @Test
    void testConfirmarCompraInexistente404() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/confirmarCompra/no-existe")
                        .header("Authorization", "Bearer clave-de-test"))
                .andExpect(status().is(404));
    }

    // RN-COM-03: al confirmarse el pago, las bicicletas quedan asignadas definitivamente.
    @Test
    void testConfirmarCompra200() throws Exception {
        Compra compra = this.crearCompraConBicis(2);

        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/confirmarCompra/" + compra.getId())
                        .header("Authorization", "Bearer clave-de-test"))
                .andExpect(status().is(200));

        assertEquals(EstadoCompra.PAGADA, this.compraDao.findById(compra.getId()).get().getEstado());
        for (Vehiculo v : this.vehiculoDao.findAll()) {
            assertEquals(this.municipio.getId(), v.getMunicipio().getId());
            assertNull(v.getHoraPrerreserva());
        }
        // Las bicicletas asignadas ya no son libres.
        assertEquals(0, this.vehiculoDao.findLibres(LocalDateTime.now().minusMinutes(30)).size());
    }

    // Si la prerreserva caducó y otra compra se llevó sus bicicletas, no se puede confirmar.
    @Test
    void testConfirmarCompraSinSusBicis409() throws Exception {
        Compra compra = this.crearCompraConBicis(2);
        Vehiculo robada = this.vehiculoDao.findByCompra(compra).get(0);
        robada.setCompra(null);
        this.vehiculoDao.save(robada);

        this.server.perform(MockMvcRequestBuilders.post("/api/vehiculos/confirmarCompra/" + compra.getId())
                        .header("Authorization", "Bearer clave-de-test"))
                .andExpect(status().is(409));
    }

    // ------------------------------------------------------------ AUXILIARES

    private Vehiculo crearBici(Municipio municipio, LocalDateTime horaPrerreserva, Compra compra) {
        Vehiculo v = new Vehiculo();
        v.setMunicipio(municipio);
        v.setHoraPrerreserva(horaPrerreserva);
        v.setCompra(compra);
        return this.vehiculoDao.save(v);
    }

    private Compra crearCompraConBicis(int cantidad) {
        Compra compra = new Compra();
        compra.setMunicipio(this.municipio);
        compra.setEmailEmpleado("pepe@pepe.com");
        compra.setCantidad(cantidad);
        compra.setImporte(cantidad * 1200L);
        compra.setHoraPrerreserva(LocalDateTime.now());
        compra.setEstado(EstadoCompra.PRERRESERVADA);
        compra = this.compraDao.save(compra);
        for (int i = 0; i < cantidad; i++)
            this.crearBici(this.municipio, compra.getHoraPrerreserva(), compra);
        return compra;
    }
}
