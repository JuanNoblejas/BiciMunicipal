package edu.uclm.esi.tysweb.bealquileres.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.times;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import edu.uclm.esi.tysweb.bealquileres.services.UserClient;
import edu.uclm.esi.tysweb.bealquileres.services.simuladorClient;

/**
 * Caso de uso Alquilar. beusu y el simulador se sustituyen por "dobles" (Mockito)
 * para poder probar cada regla sin arrancarlos.
 * Escenario: en "Villatest" hay tres estaciones:
 *   - origen  (capacidad 5) con tres bicicletas: dos activas y una no activa;
 *   - pequena (capacidad 1) vacía;
 *   - llena   (capacidad 1) con una bicicleta.
 * Y en "Otrotest" hay otra estación.
 */
@SpringBootTest
@AutoConfigureMockMvc
// BD en memoria propia: así no interfiere con las de los otros tests.
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:alquilar-test")
public class TestAlquilar {

    @Autowired
    private MockMvc server;
    @Autowired
    private MunicipioDao municipioDao;
    @Autowired
    private FeatureDao featureDao;
    @Autowired
    private EstacionDao estacionDao;
    @Autowired
    private VehiculoDao vehiculoDao;
    @Autowired
    private AlquilerDao alquilerDao;

    @Autowired
    private edu.uclm.esi.tysweb.bealquileres.services.AlquilerService alquilerService;

    @MockitoBean
    private UserClient userClient;
    @MockitoBean
    private simuladorClient simuladorClient;

    private Estacion origen, pequena, llena, otroMunicipio;
    private Vehiculo bici1, bici2, biciInactiva;

    @BeforeEach
    void preparar() {
        this.alquilerDao.deleteAll();
        this.vehiculoDao.deleteAll();
        this.estacionDao.deleteAll();
        this.featureDao.deleteAll();
        this.municipioDao.deleteAll();

        Municipio villa = this.crearMunicipio("Villatest");
        Municipio otro = this.crearMunicipio("Otrotest");
        this.origen = this.crearEstacion(villa, "CALLE ORIGEN", 39.0000, -3.9000, 5);
        this.pequena = this.crearEstacion(villa, "CALLE PEQUENA", 39.0100, -3.9100, 1);
        this.llena = this.crearEstacion(villa, "CALLE LLENA", 39.0200, -3.9200, 1);
        this.otroMunicipio = this.crearEstacion(otro, "CALLE OTRA", 40.0000, -4.0000, 5);

        this.bici1 = this.crearBici(villa, this.origen, true, 100.0);
        this.bici2 = this.crearBici(villa, this.origen, true, 40.0);
        this.biciInactiva = this.crearBici(villa, this.origen, false, 100.0);
        this.crearBici(villa, this.llena, true, 100.0);

        // Usuarios que "devuelve beusu".
        when(this.userClient.validarCiudadano("token-eva")).thenReturn(this.ciudadano("eva@test.com", true));
        when(this.userClient.validarCiudadano("token-luis")).thenReturn(this.ciudadano("luis@test.com", true));
        when(this.userClient.validarCiudadano("token-sin-pagar")).thenReturn(this.ciudadano("ana@test.com", false));
        when(this.userClient.validarCiudadano(null)).thenThrow(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión requerida"));
        when(this.userClient.validarCiudadano("token-empleado")).thenThrow(
                new ResponseStatusException(HttpStatus.FORBIDDEN, "Esta operación solo la pueden realizar los ciudadanos"));
    }

    // ------------------------------------------------- PASOS 2 Y 3

    // El ciudadano está a unos 20 m de la estación de origen: se le muestra esa
    // estación, sus bicicletas ACTIVAS con su batería y autonomía (RN-BIC-01,
    // RN-BIC-04) y, como destinos, las otras estaciones de su municipio con hueco.
    @Test
    void testEstacionCercana() throws Exception {
        JSONObject respuesta = new JSONObject(this.server.perform(this.getEstacionCercana("token-eva", 39.0001, -3.9001))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString());

        assertEquals("Villatest", respuesta.getString("municipio"));
        assertEquals(this.origen.getId(), respuesta.getJSONObject("estacion").getLong("id"));

        JSONArray bicis = respuesta.getJSONArray("bicicletas");
        assertEquals(2, bicis.length());   // la no activa no aparece
        assertEquals(this.bici1.getId(), bicis.getJSONObject(0).getLong("id"));
        assertEquals(50.0, bicis.getJSONObject(0).getDouble("autonomiaKm"));   // 100 % -> 50 km
        assertEquals(40.0, bicis.getJSONObject(1).getDouble("bateria"));
        assertEquals(20.0, bicis.getJSONObject(1).getDouble("autonomiaKm"));   // 40 % -> 20 km

        // Destinos: solo "pequena" (la de origen no, la llena no, la de otro municipio no).
        JSONArray destinos = respuesta.getJSONArray("destinos");
        assertEquals(1, destinos.length());
        assertEquals(this.pequena.getId(), destinos.getJSONObject(0).getLong("id"));
    }

    // Lejos de cualquier estación (unos 11 km): 404.
    @Test
    void testEstacionCercanaLejos404() throws Exception {
        this.server.perform(this.getEstacionCercana("token-eva", 39.1000, -3.9000))
                .andExpect(status().is(404));
    }

    @Test
    void testEstacionCercanaSinTokenYEmpleado() throws Exception {
        this.server.perform(this.getEstacionCercana(null, 39.0001, -3.9001)).andExpect(status().is(401));
        this.server.perform(this.getEstacionCercana("token-empleado", 39.0001, -3.9001)).andExpect(status().is(403));
    }

    // ------------------------------------------------- PASOS 4 A 8

    // Escenario normal: la bicicleta sale de la estación, se guarda el alquiler
    // en curso y se pide al simulador la ruta entre los puntos de las dos estaciones.
    @Test
    void testAlquilar200() throws Exception {
        JSONObject alquiler = new JSONObject(this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString());

        assertEquals("CALLE PEQUENA, 1", alquiler.getString("estacionDestino"));
        assertNull(this.vehiculoDao.findById(this.bici1.getId()).get().getEstacion());

        Alquiler guardado = this.alquilerDao.findAll().get(0);
        assertEquals("eva@test.com", guardado.getEmailCiudadano());
        assertNull(guardado.getHoraFin());
        verify(this.simuladorClient).simularAlquiler(guardado.getId(), this.bici1.getId(), "Villatest",
                this.origen.getFeature().getId(), this.pequena.getFeature().getId(), 100.0);
    }

    // RN-ALQ-02: sin el pago de 100 euros no se alquila (402).
    @Test
    void testAlquilarSinPagar402() throws Exception {
        this.server.perform(this.postAlquilar("token-sin-pagar", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(402));
        assertEquals(0, this.alquilerDao.count());
    }

    // RN-ALQ-02: no puede alquilar otra si no ha devuelto la anterior (409).
    @Test
    void testAlquilarConAlquilerPendiente409() throws Exception {
        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(200));
        String mensaje = this.server.perform(this.postAlquilar("token-eva", this.bici2.getId(), this.origen.getId()))
                .andExpect(status().is(409))
                .andReturn().getResponse().getErrorMessage();
        assertEquals(true, mensaje.startsWith("Tienes una bicicleta sin devolver"));
    }

    // RN-BIC-04: una bicicleta no activa no se puede alquilar.
    @Test
    void testAlquilarBiciInactiva409() throws Exception {
        this.server.perform(this.postAlquilar("token-eva", this.biciInactiva.getId(), this.pequena.getId()))
                .andExpect(status().is(409));
    }

    // RN-EST-03: "pequena" tiene capacidad 1. Cuando Eva va hacia ella, ya no hay
    // hueco para Luis, aunque la bicicleta de Eva todavía no haya llegado.
    @Test
    void testAlquilarDestinoSinHueco409() throws Exception {
        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(200));
        this.server.perform(this.postAlquilar("token-luis", this.bici2.getId(), this.pequena.getId()))
                .andExpect(status().is(409));
        this.server.perform(this.postAlquilar("token-luis", this.bici2.getId(), this.llena.getId()))
                .andExpect(status().is(409));
    }

    // El destino tiene que ser otra estación del mismo municipio.
    @Test
    void testAlquilarDestinoNoValido400() throws Exception {
        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.origen.getId()))
                .andExpect(status().is(400));
        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.otroMunicipio.getId()))
                .andExpect(status().is(400));
        this.server.perform(this.postAlquilar("token-eva", 999999L, this.pequena.getId()))
                .andExpect(status().is(404));
    }

    @Test
    void testAlquilarEmpleado403() throws Exception {
        this.server.perform(this.postAlquilar("token-empleado", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(403));
        verify(this.simuladorClient, never()).simularAlquiler(anyLong(), anyLong(), anyString(), anyString(), anyString(), anyDouble());
    }

    // RC-REL-01: si el simulador falla, no queda nada a medias: no hay alquiler y la
    // bicicleta sigue en su estación.
    @Test
    void testAlquilarSimuladorCaido502() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "El simulador no ha podido iniciar la ruta"))
                .when(this.simuladorClient).simularAlquiler(any(), any(), any(), any(), any(), anyDouble());

        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(502));

        assertEquals(0, this.alquilerDao.count());
        assertEquals(this.origen.getId(), this.vehiculoDao.findById(this.bici1.getId()).get().getEstacion().getId());
    }

    // RC-CON-01: Eva y Luis intentan alquilar la MISMA bicicleta a la vez.
    // Solo uno lo consigue; el otro recibe 409.
    @Test
    void testAlquilarConcurrente() throws Exception {
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        List<Future<Integer>> resultados = new ArrayList<>();
        for (String token : List.of("token-eva", "token-luis"))
            resultados.add(hilos.submit(() -> this.server
                    .perform(this.postAlquilar(token, this.bici1.getId(), this.pequena.getId()))
                    .andReturn().getResponse().getStatus()));
        List<Integer> codigos = new ArrayList<>();
        for (Future<Integer> r : resultados)
            codigos.add(r.get());
        hilos.shutdown();

        codigos.sort(null);
        assertEquals(List.of(200, 409), codigos);
        assertEquals(1, this.alquilerDao.count());
    }

    // ------------------------------------------------------------- DEJAR

    // Escenario normal: el simulador avisa de la llegada. Se cierra el alquiler,
    // la bicicleta queda en la estación de destino con la batería que dice el
    // simulador (RN-BIC-02), y Eva ya puede volver a alquilar (RN-ALQ-02).
    @Test
    void testDejar200() throws Exception {
        Long idAlquiler = this.alquilarBici1HaciaPequena();

        this.server.perform(this.postDejar(idAlquiler, "Bearer clave-de-test", 1500, 97))
                .andExpect(status().is(200));

        Alquiler alquiler = this.alquilerDao.findById(idAlquiler).get();
        assertNotNull(alquiler.getHoraFin());
        Vehiculo bici = this.vehiculoDao.findById(this.bici1.getId()).get();
        assertEquals(this.pequena.getId(), bici.getEstacion().getId());
        assertEquals(97.0, bici.getBateria());
        assertEquals(1.5, bici.getDistanciaTotal());   // en km
        assertNotNull(bici.getHoraLlegada());
        assertEquals(this.pequena.getFeature().getLatitude(), bici.getLatitud());

        // Ahora Eva puede alquilar otra vez: la misma bicicleta, de vuelta al origen.
        this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.origen.getId()))
                .andExpect(status().is(200));
    }

    // Solo el simulador (con la clave de los backends) puede registrar la devolución.
    @Test
    void testDejarSinClave403() throws Exception {
        Long idAlquiler = this.alquilarBici1HaciaPequena();
        this.server.perform(this.postDejar(idAlquiler, null, 1500, 97)).andExpect(status().is(403));
        this.server.perform(this.postDejar(idAlquiler, "Bearer otra-clave", 1500, 97)).andExpect(status().is(403));
        assertNull(this.alquilerDao.findById(idAlquiler).get().getHoraFin());
    }

    // El simulador reintenta si no recibe respuesta: repetir el aviso no cambia nada.
    @Test
    void testDejarDosVeces() throws Exception {
        Long idAlquiler = this.alquilarBici1HaciaPequena();
        this.server.perform(this.postDejar(idAlquiler, "Bearer clave-de-test", 1500, 97))
                .andExpect(status().is(200));
        var horaFin = this.alquilerDao.findById(idAlquiler).get().getHoraFin();

        this.server.perform(this.postDejar(idAlquiler, "Bearer clave-de-test", 3000, 50))
                .andExpect(status().is(200));

        assertEquals(horaFin, this.alquilerDao.findById(idAlquiler).get().getHoraFin());
        assertEquals(97.0, this.vehiculoDao.findById(this.bici1.getId()).get().getBateria());
    }

    @Test
    void testDejarNoExiste404() throws Exception {
        this.server.perform(this.postDejar(999999L, "Bearer clave-de-test", 1500, 97))
                .andExpect(status().is(404));
    }

    // RN-BIC-03: la batería se carga un 25 % por hora en la estación.
    // bici2 tiene un 40 % y llegó hace 2 horas: ahora tiene un 90 %.
    @Test
    void testBateriaSeCargaEnLaEstacion() throws Exception {
        this.bici2.setHoraLlegada(java.time.LocalDateTime.now().minusHours(2));
        this.vehiculoDao.save(this.bici2);

        JSONObject respuesta = new JSONObject(this.server.perform(this.getEstacionCercana("token-eva", 39.0001, -3.9001))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString());
        assertEquals(90.0, respuesta.getJSONArray("bicicletas").getJSONObject(1).getDouble("bateria"), 0.1);
    }

    // Si el simulador se reinicia, los alquileres en curso se le vuelven a enviar.
    @Test
    void testReanudarAlquileres() throws Exception {
        Long idAlquiler = this.alquilarBici1HaciaPequena();
        this.alquilerService.reanudarAlquileres();
        // Una vez al alquilar y otra al reanudar.
        verify(this.simuladorClient, times(2)).simularAlquiler(idAlquiler, this.bici1.getId(), "Villatest",
                this.origen.getFeature().getId(), this.pequena.getFeature().getId(), 100.0);

        // Un alquiler ya terminado no se vuelve a enviar.
        this.server.perform(this.postDejar(idAlquiler, "Bearer clave-de-test", 1500, 97));
        this.alquilerService.reanudarAlquileres();
        verify(this.simuladorClient, times(2)).simularAlquiler(any(), any(), any(), any(), any(), anyDouble());
    }

    // --------------------------------------------------------- AUXILIARES

    private Long alquilarBici1HaciaPequena() throws Exception {
        String json = this.server.perform(this.postAlquilar("token-eva", this.bici1.getId(), this.pequena.getId()))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();
        return new JSONObject(json).getLong("id");
    }

    private RequestBuilder postDejar(Long idAlquiler, String authorization, double metros, double bateria) throws Exception {
        var peticion = MockMvcRequestBuilders.post("/api/alquileres/dejar/" + idAlquiler)
                .contentType("application/json")
                .content(new JSONObject().put("distanciaMetros", metros).put("bateria", bateria).toString());
        return authorization == null ? peticion : peticion.header("Authorization", authorization);
    }

    private RequestBuilder getEstacionCercana(String token, double latitud, double longitud) {
        var peticion = MockMvcRequestBuilders.get("/api/alquileres/estacionCercana")
                .param("latitud", String.valueOf(latitud))
                .param("longitud", String.valueOf(longitud));
        return token == null ? peticion : peticion.header("sessionToken", token);
    }

    private RequestBuilder postAlquilar(String token, Long idBicicleta, Long idEstacionDestino) throws Exception {
        return MockMvcRequestBuilders.post("/api/alquileres/alquilar")
                .header("sessionToken", token)
                .contentType("application/json")
                .content(new JSONObject()
                        .put("idBicicleta", idBicicleta)
                        .put("idEstacionDestino", idEstacionDestino).toString());
    }

    private UserSessionDto ciudadano(String email, boolean pagado) {
        return new UserSessionDto("token", email, "Nombre", "Apellidos", email,
                null, null, null, true, pagado);
    }

    private Municipio crearMunicipio(String nombre) {
        Municipio m = new Municipio();
        m.setName(nombre);
        return this.municipioDao.save(m);
    }

    private Estacion crearEstacion(Municipio municipio, String calle, double lat, double lon, int capacidad) {
        Feature f = new Feature();
        f.setMunicipio(municipio);
        f.setName(calle);
        f.setNumber("1");
        f.setLatitude(lat);
        f.setLongitude(lon);
        f = this.featureDao.save(f);

        Estacion e = new Estacion();
        e.setFeature(f);
        e.setMunicipio(municipio);
        e.setCapacidad(capacidad);
        return this.estacionDao.save(e);
    }

    private Vehiculo crearBici(Municipio municipio, Estacion estacion, boolean activa, double bateria) {
        Vehiculo v = new Vehiculo();
        v.setMunicipio(municipio);
        v.setEstacion(estacion);
        v.setActivo(activa);
        v.setBateria(bateria);
        return this.vehiculoDao.save(v);
    }
}
