package edu.uclm.esi.tysweb.beusu.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.util.ReflectionTestUtils;

import com.warrenstrange.googleauth.GoogleAuthenticator;
import edu.uclm.esi.tysweb.beusu.dao.TokenDao;
import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.model.Token;
import edu.uclm.esi.tysweb.beusu.model.User;

/**
 * Casos de prueba de la gestión de cuentas (Capítulo 16 del libro, Figuras 326 y 360).
 * Se ejecutan contra la base de datos H2 en memoria de src/test/resources,
 * por lo que no modifican la base de datos MySQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
public class TestAccounts {

    @Autowired
    private MockMvc server;

    @Autowired
    private UserDao userDao;

    @Autowired
    private TokenDao tokenDao;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // Firma de ejemplo: una imagen PNG de 1x1 píxeles, como la que envía el canvas.
    private static final String FIRMA = "data:image/png;base64,"
            + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=";

    // Antes de cada caso dejamos la base de datos con dos usuarios conocidos:
    // Pepe, con la cuenta confirmada, y Ana, con la cuenta pendiente de confirmar.
    @BeforeEach
    void prepararUsuarios() {
        this.tokenDao.deleteAll();
        this.userDao.deleteAll();
        this.crearUsuario("Pepe", "pepe@pepe.com", "Pepe1234!", true);
        this.crearUsuario("Ana", "ana@ana.com", "Ana12345!", false);
    }

    // ---------------------------------------------------------------- LOGIN

    // Escenario normal y escenarios alternativos del caso de uso Login
    // (como en la Figura 360 del libro, pero con los códigos elegidos en DA-HTTP-01).
    @ParameterizedTest
    @CsvSource({
        "pepe@pepe.com, Pepe1234!, 200",    // credenciales correctas
        "pepe@pepe.com, Pepe12345!, 401",   // contraseña incorrecta
        "nadie@pepe.com, Pepe1234!, 401",   // el usuario no existe
        "ana@ana.com, Ana12345!, 403"       // cuenta todavía no confirmada (RN-CUE-01)
    })
    void testLogin(String email, String pwd, int expectedCode) throws Exception {
        JSONObject jso = new JSONObject()
                .put("email", email)
                .put("pwd", pwd);

        RequestBuilder request = MockMvcRequestBuilders
                .post("/users/login")
                .contentType("application/json")
                .content(jso.toString());

        this.server.perform(request)
                .andExpect(status().is(expectedCode));
    }

    @Test
    void testLoginSinDatos400() throws Exception {
        RequestBuilder request = MockMvcRequestBuilders
                .post("/users/login")
                .contentType("application/json")
                .content("{}");

        this.server.perform(request)
                .andExpect(status().is(400));
    }

    // El login correcto devuelve el token de sesión (RT-AUT-01) y nunca la contraseña.
    @Test
    void testLoginDevuelveToken() throws Exception {
        JSONObject respuesta = this.login("pepe@pepe.com", "Pepe1234!");

        assertNotNull(respuesta.optString("sessionToken", null));
        assertEquals(36, respuesta.getString("sessionToken").length());
        assertEquals("Pepe", respuesta.getString("userName"));
        assertEquals(false, respuesta.has("password"));
        assertEquals(false, respuesta.has("pwd"));
    }

    // ------------------------------------------------- VALIDACIÓN DE LA SESIÓN

    // bealquileres valida el token preguntando a beusu (RT-AUT-02).
    @Test
    void testValidateSession200() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");

        String body = this.server.perform(MockMvcRequestBuilders
                        .get("/users/validateSession")
                        .param("sessionToken", token))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();

        JSONObject user = new JSONObject(body);
        assertEquals("pepe@pepe.com", user.getString("email"));
        assertEquals("Ciudad Real", user.getString("municipio"));
    }

    @Test
    void testValidateSessionTokenFalso401() throws Exception {
        this.server.perform(MockMvcRequestBuilders
                        .get("/users/validateSession")
                        .param("sessionToken", "token-que-no-existe"))
                .andExpect(status().is(401));
    }

    // El token de sesión caduca según token.sesion.caducidad.minutos.
    @Test
    void testValidateSessionCaducada401() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");

        User pepe = this.userDao.findByEmail("pepe@pepe.com").get();
        pepe.setHoraSessionToken(LocalDateTime.now().minusDays(2));
        this.userDao.save(pepe);

        this.server.perform(MockMvcRequestBuilders
                        .get("/users/validateSession")
                        .param("sessionToken", token))
                .andExpect(status().is(401));
    }

    // Tras el logout, el token deja de ser válido.
    @Test
    void testLogout() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");

        this.server.perform(MockMvcRequestBuilders
                        .post("/users/logout")
                        .param("sessionToken", token))
                .andExpect(status().is(204));

        this.server.perform(MockMvcRequestBuilders
                        .get("/users/validateSession")
                        .param("sessionToken", token))
                .andExpect(status().is(401));
    }

    // ------------------------------------------------------------- REGISTRO

    // Escenario normal del Registro (libro, Figura 326). Consulta realmente a idee.es.
    @Test
    void testRegister200() throws Exception {
        JSONObject jso = this.registro("luis@luis.com", "Ciudad Real", "Luis1234!", "Luis1234!", 38.98, -3.92);

        this.server.perform(this.putRegister(jso))
                .andExpect(status().is(200));

        // Se ha guardado la cuenta pendiente de confirmar, con la contraseña cifrada
        // (RC-SEC-01) y con su token de confirmación.
        User luis = this.userDao.findByEmail("luis@luis.com").get();
        assertEquals(false, luis.isConfirmado());
        assertEquals(false, luis.getPassword().equals("Luis1234!"));
        assertEquals(1, this.tokenDao.findAll().stream()
                .filter(t -> t.getUser().getId().equals(luis.getId())).count());
    }

    // Datos no válidos: la petición se rechaza con 400 antes de consultar a idee.es
    // (libro, Figuras 346 y 359: un caso de prueba parametrizado por cada situación).
    @ParameterizedTest
    @CsvSource({
        "luis@luis.com, Luis1234!, Luis1234?, 38.98, -3.92, Las contraseñas no coinciden",
        "luis@luis.com, luis1234,  luis1234,  38.98, -3.92, La contraseña debe tener",
        "luis@luis.com, Lu1!,      Lu1!,      38.98, -3.92, La contraseña debe tener",
        "luis.com,      Luis1234!, Luis1234!, 38.98, -3.92, El correo electrónico no es válido",
        "luis@luis.com, Luis1234!, Luis1234!, 500,   -3.92, La latitud debe estar",
        "luis@luis.com, Luis1234!, Luis1234!, 38.98, -200,  La latitud debe estar"
    })
    void testRegister400(String email, String pwd1, String pwd2, double latitud,
                         double longitud, String expectedMessage) throws Exception {
        JSONObject jso = this.registro(email, "Ciudad Real", pwd1, pwd2, latitud, longitud);

        // En MockMvc no hay servidor real, así que el mensaje de la
        // ResponseStatusException se lee con getErrorMessage().
        String message = this.server.perform(this.putRegister(jso))
                .andExpect(status().is(400))
                .andReturn().getResponse().getErrorMessage();

        assertEquals(true, message.startsWith(expectedMessage));
        assertEquals(false, this.userDao.findByEmail(email.trim()).isPresent());
    }

    // Escenario alternativo 2: ya existe una cuenta activa con ese correo.
    @Test
    void testRegisterCuentaActiva409() throws Exception {
        JSONObject jso = this.registro("pepe@pepe.com", "Ciudad Real", "Pepe1234!", "Pepe1234!", 38.98, -3.92);

        this.server.perform(this.putRegister(jso))
                .andExpect(status().is(409));
    }

    // Escenario alternativo 3: el municipio no existe en idee.es.
    @Test
    void testRegisterMunicipioInexistente404() throws Exception {
        JSONObject jso = this.registro("luis@luis.com", "Municipioquenoexiste", "Luis1234!", "Luis1234!", 38.98, -3.92);

        this.server.perform(this.putRegister(jso))
                .andExpect(status().is(404));
        assertEquals(false, this.userDao.findByEmail("luis@luis.com").isPresent());
    }

    // Escenario alternativo 1 (RN-CUE-05): la cuenta existe pero no está activa.
    // Se sustituye la información y se genera un token nuevo (el anterior deja de valer).
    @Test
    void testRegisterCuentaNoActivaSeSustituye() throws Exception {
        this.server.perform(this.putRegister(
                this.registro("luis@luis.com", "Ciudad Real", "Luis1234!", "Luis1234!", 38.98, -3.92)))
                .andExpect(status().is(200));
        String primerToken = this.tokenDao.findAll().get(0).getId();

        this.server.perform(this.putRegister(
                this.registro("luis@luis.com", "Ciudad Real", "Nueva1234!", "Nueva1234!", 38.98, -3.92)))
                .andExpect(status().is(200));

        assertEquals(1, this.userDao.findAll().stream()
                .filter(u -> u.getEmail().equals("luis@luis.com")).count());
        assertEquals(1, this.tokenDao.findAll().size());
        assertEquals(false, this.tokenDao.findById(primerToken).isPresent());
    }

    // ------------------------------------------------------ CONFIRMAR CUENTA

    // Escenario normal (libro, Figuras 644 y 647): se guarda la fecha de validación,
    // el token se borra (no se puede reutilizar) y se redirige a la página de login.
    @Test
    void testConfirm302() throws Exception {
        String tokenId = this.crearTokenParaAna();

        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/" + tokenId))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4200/login"));

        assertEquals(true, this.userDao.findByEmail("ana@ana.com").get().isConfirmado());
        assertEquals(false, this.tokenDao.findById(tokenId).isPresent());

        // Ahora Ana ya puede iniciar sesión (RN-CUE-01).
        this.login("ana@ana.com", "Ana12345!");
    }

    // Escenario alternativo 1: el token ha caducado (RN-CUE-03).
    @Test
    void testConfirmTokenCaducado410() throws Exception {
        String tokenId = this.crearTokenParaAna();
        Token token = this.tokenDao.findById(tokenId).get();
        // Simulamos que el token se creó hace 2 días (la caducidad es de 1440 minutos).
        ReflectionTestUtils.setField(token, "time", System.currentTimeMillis() - 2L * 24 * 60 * 60 * 1000);
        this.tokenDao.save(token);

        String message = this.server.perform(MockMvcRequestBuilders.get("/users/confirm/" + tokenId))
                .andExpect(status().is(410))
                .andReturn().getResponse().getErrorMessage();

        assertEquals(true, message.contains("inicia de nuevo el proceso de creación de cuenta"));
        assertEquals(false, this.userDao.findByEmail("ana@ana.com").get().isConfirmado());
    }

    // El token no existe.
    @Test
    void testConfirmTokenInexistente404() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/token-que-no-existe"))
                .andExpect(status().is(404));
    }

    // Escenario alternativo 2: la cuenta ya está activa y se vuelve a pulsar el enlace.
    // Como el token se borró al confirmar (Figura 644), se responde 404.
    @Test
    void testConfirmDosVeces() throws Exception {
        String tokenId = this.crearTokenParaAna();

        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/" + tokenId))
                .andExpect(status().is(302));
        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/" + tokenId))
                .andExpect(status().is(404));

        assertEquals(true, this.userDao.findByEmail("ana@ana.com").get().isConfirmado());
    }

    // ------------------------------------------ SOLICITAR NUEVA CONTRASEÑA

    // Escenario normal: la cuenta existe y está activa; se genera un token temporal.
    @Test
    void testRequestPasswordReset204() throws Exception {
        this.server.perform(this.postRequestReset("pepe@pepe.com"))
                .andExpect(status().is(204));

        User pepe = this.userDao.findByEmail("pepe@pepe.com").get();
        assertNotNull(pepe.getTokenRecuperacion());
        assertNotNull(pepe.getHoraTokenRecuperacion());
    }

    // RC-SEC-03: la respuesta es idéntica exista o no el correo, y esté o no activa
    // la cuenta. Así nadie puede averiguar qué correos están registrados.
    @ParameterizedTest
    @CsvSource({ "pepe@pepe.com", "nadie@pepe.com", "ana@ana.com" })
    void testRequestPasswordResetRespuestaNeutra(String email) throws Exception {
        String body = this.server.perform(this.postRequestReset(email))
                .andExpect(status().is(204))
                .andReturn().getResponse().getContentAsString();
        assertEquals("", body);
    }

    // Escenario alternativo 1: el correo no corresponde a ninguna cuenta. No se toca nada.
    // Tampoco se genera token para una cuenta que no está activa (precondición).
    @Test
    void testRequestPasswordResetSinCuentaActiva() throws Exception {
        this.server.perform(this.postRequestReset("nadie@pepe.com")).andExpect(status().is(204));
        this.server.perform(this.postRequestReset("ana@ana.com")).andExpect(status().is(204));

        assertEquals(0, this.userDao.findAll().stream()
                .filter(u -> u.getTokenRecuperacion() != null).count());
    }

    // Escenario alternativo 2: ya había una solicitud. El token anterior deja de valer.
    @Test
    void testRequestPasswordResetDosVeces() throws Exception {
        this.server.perform(this.postRequestReset("pepe@pepe.com")).andExpect(status().is(204));
        String primerToken = this.userDao.findByEmail("pepe@pepe.com").get().getTokenRecuperacion();

        this.server.perform(this.postRequestReset("pepe@pepe.com")).andExpect(status().is(204));
        String segundoToken = this.userDao.findByEmail("pepe@pepe.com").get().getTokenRecuperacion();

        assertEquals(false, primerToken.equals(segundoToken));
        assertEquals(false, this.userDao.findByTokenRecuperacion(primerToken).isPresent());
    }

    @Test
    void testRequestPasswordResetSinEmail400() throws Exception {
        this.server.perform(this.postRequestReset(""))
                .andExpect(status().is(400));
    }

    // ---------------------------------------------- CREAR NUEVA CONTRASEÑA

    // Pasos 1 a 3: el enlace del correo llega a beusu, que valida el token y
    // redirige a la página de cambio de contraseña de feayto.
    @Test
    void testEnlaceRecuperacionValido302() throws Exception {
        String token = this.darTokenRecuperacionAPepe(0);

        this.server.perform(MockMvcRequestBuilders.get("/users/reset-password/" + token))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4200/crear-nueva-contrasena?token=" + token));
    }

    // Escenario alternativo: token caducado o inexistente. En los dos casos se redirige
    // al mismo sitio, sin revelar cuál de las dos condiciones se cumple.
    @Test
    void testEnlaceRecuperacionCaducadoOInexistente() throws Exception {
        String caducado = this.darTokenRecuperacionAPepe(60);

        this.server.perform(MockMvcRequestBuilders.get("/users/reset-password/" + caducado))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4200/crear-nueva-contrasena?error=token"));
        this.server.perform(MockMvcRequestBuilders.get("/users/reset-password/no-existe"))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4200/crear-nueva-contrasena?error=token"));
    }

    // Pasos 4 y 5: se guarda la nueva contraseña; la antigua deja de valer
    // y el token no puede volver a usarse (RC-SEC-04).
    @Test
    void testResetPassword204() throws Exception {
        String token = this.darTokenRecuperacionAPepe(0);

        this.server.perform(this.postResetPassword(token, "Nueva1234!", "Nueva1234!"))
                .andExpect(status().is(204));

        this.login("pepe@pepe.com", "Nueva1234!");
        this.server.perform(MockMvcRequestBuilders.post("/users/login")
                        .contentType("application/json")
                        .content(new JSONObject().put("email", "pepe@pepe.com").put("pwd", "Pepe1234!").toString()))
                .andExpect(status().is(401));
        this.server.perform(this.postResetPassword(token, "Otra1234!", "Otra1234!"))
                .andExpect(status().is(404));
    }

    // Escenario alternativo: caducado e inexistente devuelven el mismo código y mensaje.
    // El token tiene 1 hora: está caducado con la caducidad de recuperación (30 min),
    // aunque no lo estaría con la de confirmación de cuenta (1440 min): RN-CUE-04.
    @Test
    void testResetPasswordCaducadoIgualQueInexistente() throws Exception {
        String caducado = this.darTokenRecuperacionAPepe(60);

        String mensajeCaducado = this.server.perform(this.postResetPassword(caducado, "Nueva1234!", "Nueva1234!"))
                .andExpect(status().is(404))
                .andReturn().getResponse().getErrorMessage();
        String mensajeInexistente = this.server.perform(this.postResetPassword("no-existe", "Nueva1234!", "Nueva1234!"))
                .andExpect(status().is(404))
                .andReturn().getResponse().getErrorMessage();

        assertEquals(mensajeInexistente, mensajeCaducado);
        this.login("pepe@pepe.com", "Pepe1234!");
    }

    @ParameterizedTest
    @CsvSource({
        "Nueva1234!, Nueva1234?, Las contraseñas no coinciden",
        "nueva1234,  nueva1234,  La contraseña debe tener"
    })
    void testResetPassword400(String password, String confirmation, String expectedMessage) throws Exception {
        String token = this.darTokenRecuperacionAPepe(0);

        String message = this.server.perform(this.postResetPassword(token, password.trim(), confirmation.trim()))
                .andExpect(status().is(400))
                .andReturn().getResponse().getErrorMessage();

        assertEquals(true, message.startsWith(expectedMessage));
    }

    // ------------------------------------------------- REGISTRO DEL CIUDADANO

    // Escenario normal: sin municipio ni coordenadas, y sin consultar a idee.es.
    @Test
    void testRegisterCiudadano200() throws Exception {
        this.server.perform(this.putRegisterCiudadano("Eva", "eva@eva.com", "Eva12345!", "Eva12345!"))
                .andExpect(status().is(200));

        User eva = this.userDao.findByEmail("eva@eva.com").get();
        assertEquals(true, eva.isCiudadano());
        assertEquals(null, eva.getMunicipio());
        assertEquals(false, eva.isConfirmado());
        assertEquals(false, eva.isPagado());
        assertEquals(1, this.tokenDao.findAll().stream()
                .filter(t -> t.getUser().getId().equals(eva.getId())).count());
    }

    @ParameterizedTest
    @CsvSource({
        "eva@eva.com, Eva12345!, Eva12345?, Las contraseñas no coinciden",
        "eva@eva.com, eva12345,  eva12345,  La contraseña debe tener",
        "eva.com,     Eva12345!, Eva12345!, El correo electrónico no es válido"
    })
    void testRegisterCiudadano400(String email, String pwd1, String pwd2, String expectedMessage) throws Exception {
        String message = this.server.perform(this.putRegisterCiudadano("Eva", email.trim(), pwd1.trim(), pwd2.trim()))
                .andExpect(status().is(400))
                .andReturn().getResponse().getErrorMessage();
        assertEquals(true, message.startsWith(expectedMessage));
    }

    @Test
    void testRegisterCiudadanoCuentaActiva409() throws Exception {
        this.server.perform(this.putRegisterCiudadano("Pepe", "pepe@pepe.com", "Pepe1234!", "Pepe1234!"))
                .andExpect(status().is(409));
    }

    // RN-CUE-05: al registrarse otra vez con una cuenta no activa se sustituye
    // TODA la información previa (no solo la contraseña).
    @Test
    void testRegisterCiudadanoSustituyeInformacion() throws Exception {
        this.server.perform(this.putRegisterCiudadano("Eva", "eva@eva.com", "Eva12345!", "Eva12345!"))
                .andExpect(status().is(200));
        this.server.perform(this.putRegisterCiudadano("Evangelina", "eva@eva.com", "Otra1234!", "Otra1234!"))
                .andExpect(status().is(200));

        User eva = this.userDao.findByEmail("eva@eva.com").get();
        assertEquals("Evangelina", eva.getNombre());
        assertEquals(1, this.tokenDao.findAll().size());
    }

    // Un nombre con espacios y tildes no puede romper el login (antes daba 500
    // porque la cookie "nombre" no admite espacios).
    @Test
    void testLoginNombreConEspacios() throws Exception {
        this.crearCiudadano("José María", "jm@jm.com", "Jose1234!");

        String cookies = String.join(" | ", this.server.perform(MockMvcRequestBuilders
                        .post("/users/login")
                        .contentType("application/json")
                        .content(new JSONObject().put("email", "jm@jm.com").put("pwd", "Jose1234!").toString()))
                .andExpect(status().is(200))
                .andReturn().getResponse().getHeaders("Set-Cookie"));
        assertEquals(true, cookies.contains("nombre=Jos%C3%A9%20Mar%C3%ADa"));
    }

    // El ciudadano confirma su cuenta: se le lleva al login de feusu, no al de feayto.
    @Test
    void testConfirmCiudadanoRedirigeAFeusu() throws Exception {
        this.server.perform(this.putRegisterCiudadano("Eva", "eva@eva.com", "Eva12345!", "Eva12345!"))
                .andExpect(status().is(200));
        String tokenId = this.tokenDao.findAll().get(0).getId();

        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/" + tokenId))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4300/login"));
        assertEquals(true, this.userDao.findByEmail("eva@eva.com").get().isConfirmado());
    }

    // El enlace de recuperación de un ciudadano lleva a la página de feusu.
    @Test
    void testEnlaceRecuperacionCiudadanoRedirigeAFeusu() throws Exception {
        User eva = this.crearCiudadano("Eva", "eva@eva.com", "Eva12345!");
        eva.setTokenRecuperacion("token-de-eva");
        eva.setHoraTokenRecuperacion(LocalDateTime.now());
        this.userDao.save(eva);

        this.server.perform(MockMvcRequestBuilders.get("/users/reset-password/token-de-eva"))
                .andExpect(status().is(302))
                .andExpect(redirectedUrl("http://localhost:4300/crear-nueva-contrasena?token=token-de-eva"));
    }

    // ------------------------------------------------------ FIRMA DEL CIUDADANO

    // La firma del canvas se guarda como imagen PNG en la base de datos y, cuando
    // el ciudadano inicia sesión, se le devuelve con GET /users/firma.
    @Test
    void testRegisterCiudadanoGuardaFirma() throws Exception {
        this.server.perform(this.putRegisterCiudadano("Eva", "eva@eva.com", "Eva12345!", "Eva12345!"))
                .andExpect(status().is(200));
        byte[] png = java.util.Base64.getDecoder().decode(FIRMA.substring("data:image/png;base64,".length()));
        User eva = this.userDao.findByEmail("eva@eva.com").get();
        assertEquals(true, java.util.Arrays.equals(png, eva.getFirma()));

        eva.setHoraConfirmacion(LocalDateTime.now());
        this.userDao.save(eva);
        String token = this.login("eva@eva.com", "Eva12345!").getString("sessionToken");
        var respuesta = this.server.perform(MockMvcRequestBuilders.get("/users/firma").param("sessionToken", token))
                .andExpect(status().is(200))
                .andReturn().getResponse();
        assertEquals("image/png", respuesta.getContentType());
        assertEquals(true, java.util.Arrays.equals(png, respuesta.getContentAsByteArray()));
        // La firma no viaja dentro del JSON del usuario.
        assertEquals(false, this.login("eva@eva.com", "Eva12345!").has("firma"));
    }

    // Sin firma, o con algo que no es una imagen PNG, no se crea la cuenta.
    @ParameterizedTest
    // (Se separa con '|' porque la propia firma lleva una coma.)
    @CsvSource(delimiter = '|', nullValues = "SIN_FIRMA", value = {
        "SIN_FIRMA                         | La firma es obligatoria",
        "data:image/jpeg;base64,AAAA       | La firma es obligatoria",
        "data:image/png;base64,aG9sYQ==    | La firma no es una imagen válida",
        "data:image/png;base64,¡no-base64! | La firma no es una imagen válida"
    })
    void testRegisterCiudadanoFirmaNoValida400(String firma, String expectedMessage) throws Exception {
        String message = this.server.perform(this.putRegisterCiudadano("Eva", "eva@eva.com", "Eva12345!", "Eva12345!", firma))
                .andExpect(status().is(400))
                .andReturn().getResponse().getErrorMessage();
        assertEquals(true, message.startsWith(expectedMessage));
        assertEquals(false, this.userDao.findByEmail("eva@eva.com").isPresent());
    }

    @Test
    void testFirmaSinSesion401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/users/firma")).andExpect(status().is(401));
    }

    // Un empleado no tiene firma: 404.
    @Test
    void testFirmaEmpleado404() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");
        this.server.perform(MockMvcRequestBuilders.get("/users/firma").param("sessionToken", token))
                .andExpect(status().is(404));
    }

    // validateSession informa a bealquileres de que es ciudadano y de si ha pagado.
    @Test
    void testValidateSessionCiudadano() throws Exception {
        this.crearCiudadano("Eva", "eva@eva.com", "Eva12345!");
        String token = this.login("eva@eva.com", "Eva12345!").getString("sessionToken");

        String body = this.server.perform(MockMvcRequestBuilders
                        .get("/users/validateSession").param("sessionToken", token))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();

        JSONObject user = new JSONObject(body);
        assertEquals(true, user.getBoolean("ciudadano"));
        assertEquals(false, user.getBoolean("pagado"));
        assertEquals(true, user.isNull("municipio"));
        assertEquals(false, user.has("idPago"));
    }

    // ----------------------------------------------------------------- PAGOS
    // (las llamadas reales a Stripe se prueban aparte, con la clave de pruebas)

    @Test
    void testPrepaySinSesion401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/payments/prepay"))
                .andExpect(status().is(401));
    }

    // Solo pagan el alta los ciudadanos.
    @Test
    void testPrepayEmpleado403() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");
        this.server.perform(MockMvcRequestBuilders.get("/payments/prepay").param("sessionToken", token))
                .andExpect(status().is(403));
    }

    @Test
    void testPrepayYaPagado409() throws Exception {
        User eva = this.crearCiudadano("Eva", "eva@eva.com", "Eva12345!");
        eva.setHoraPago(LocalDateTime.now());
        this.userDao.save(eva);
        String token = this.login("eva@eva.com", "Eva12345!").getString("sessionToken");

        this.server.perform(MockMvcRequestBuilders.get("/payments/prepay").param("sessionToken", token))
                .andExpect(status().is(409));
    }

    // Como en la Figura 666: no se puede confirmar un pago que no se ha iniciado.
    @Test
    void testConfirmSinPrepay403() throws Exception {
        this.crearCiudadano("Eva", "eva@eva.com", "Eva12345!");
        String token = this.login("eva@eva.com", "Eva12345!").getString("sessionToken");

        this.server.perform(MockMvcRequestBuilders.get("/payments/confirm").param("sessionToken", token))
                .andExpect(status().is(403));
        assertEquals(false, this.userDao.findByEmail("eva@eva.com").get().isPagado());
    }

    // --------------------------------------- PAGO DE COMPRAS DE BICICLETAS
    // (en los tests bealquileres "no está arrancado": se prueba lo que no lo necesita)

    @Test
    void testPrepayCompraSinSesion401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/payments/prepayCompra").param("idCompra", "x"))
                .andExpect(status().is(401));
    }

    // Solo los empleados compran bicicletas.
    @Test
    void testPrepayCompraCiudadano403() throws Exception {
        this.crearCiudadano("Eva", "eva@eva.com", "Eva12345!");
        String token = this.login("eva@eva.com", "Eva12345!").getString("sessionToken");
        this.server.perform(MockMvcRequestBuilders.get("/payments/prepayCompra")
                        .param("sessionToken", token).param("idCompra", "x"))
                .andExpect(status().is(403));
    }

    // Si bealquileres no responde, no se puede saber el importe: 502 controlado.
    @Test
    void testPrepayCompraBealquileresNoDisponible502() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");
        this.server.perform(MockMvcRequestBuilders.get("/payments/prepayCompra")
                        .param("sessionToken", token).param("idCompra", "x"))
                .andExpect(status().is(502));
    }

    // Como en la Figura 666: no se puede confirmar un pago que no se ha iniciado.
    @Test
    void testConfirmCompraSinPrepay403() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");
        this.server.perform(MockMvcRequestBuilders.get("/payments/confirmCompra")
                        .param("sessionToken", token).param("idCompra", "x"))
                .andExpect(status().is(403));
    }

    // -------------------------------------------- REGISTRO DE PETICIONES

    // RT-LOG-01 / RC-AUD-02: cada petición deja una línea con método, recurso y resultado.
    @Test
    void testRegistroDePeticiones(CapturedOutput output) throws Exception {
        this.login("pepe@pepe.com", "Pepe1234!");

        assertEquals(true, output.getOut().contains("PETICION POST /users/login -> 200"));
        // RC-SEC-05: la contraseña del cuerpo no se registra.
        assertEquals(false, output.getOut().contains("Pepe1234!"));
    }

    // RC-SEC-05: los tokens no se registran, ni en los parámetros ni en la ruta.
    @Test
    void testRegistroNoGuardaTokens(CapturedOutput output) throws Exception {
        this.server.perform(MockMvcRequestBuilders.get("/users/validateSession")
                .param("sessionToken", "tokenSecretoDeSesion"));
        this.server.perform(MockMvcRequestBuilders.get("/users/confirm/tokenSecretoDeCuenta"));
        this.server.perform(MockMvcRequestBuilders.get("/users/reset-password/tokenSecretoDeClave"));

        assertEquals(true, output.getOut().contains("PETICION GET /users/validateSession -> 401"));
        assertEquals(true, output.getOut().contains("PETICION GET /users/confirm/*** -> 404"));
        assertEquals(true, output.getOut().contains("PETICION GET /users/reset-password/*** -> 302"));
        assertEquals(false, output.getOut().contains("tokenSecreto"));
    }

    // ---------------------------------------------------------- DOBLE FACTOR

    // Activar el doble factor exige sesión: ya no basta con conocer un email.
    @Test
    void testActivar2FASinSesion401() throws Exception {
        this.server.perform(MockMvcRequestBuilders.post("/users/activate2FA"))
                .andExpect(status().is(401));
        this.server.perform(MockMvcRequestBuilders.post("/users/activate2FA").param("sessionToken", "falso"))
                .andExpect(status().is(401));
    }

    // Activar: se recibe la URL del QR; el 2FA no queda activo hasta escribir un
    // código correcto de Google Authenticator.
    @Test
    void testActivarYConfirmar2FA() throws Exception {
        String token = this.login("pepe@pepe.com", "Pepe1234!").getString("sessionToken");

        String url = this.server.perform(MockMvcRequestBuilders.post("/users/activate2FA").param("sessionToken", token))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();
        assertEquals(true, url.startsWith("otpauth://totp/BiciMunicipal%3Apepe%40pepe.com?secret="));
        User pepe = this.userDao.findByEmail("pepe@pepe.com").get();
        assertEquals(false, pepe.isFa2Activated());

        String bueno = this.codigo(pepe.getSecretKey());
        String malo = String.format("%06d", (Integer.parseInt(bueno) + 1) % 1000000);
        this.server.perform(this.postVerify2FA(token, malo)).andExpect(status().is(400));
        assertEquals(false, this.userDao.findByEmail("pepe@pepe.com").get().isFa2Activated());

        this.server.perform(this.postVerify2FA(token, bueno)).andExpect(status().is(204));
        assertEquals(true, this.userDao.findByEmail("pepe@pepe.com").get().isFa2Activated());
    }

    // Login con el doble factor activado: la contraseña sola no da sesión; hace
    // falta además el código (login2FA).
    @Test
    void testLoginCon2FA() throws Exception {
        User pepe = this.userDao.findByEmail("pepe@pepe.com").get();
        pepe.setSecretKey(new GoogleAuthenticator().createCredentials().getKey());
        pepe.setFa2Activated(true);
        this.userDao.save(pepe);

        // Paso 1: contraseña correcta, pero todavía sin sesión.
        JSONObject respuesta = this.login("pepe@pepe.com", "Pepe1234!");
        assertEquals(true, respuesta.getBoolean("requiere2FA"));
        assertEquals(false, respuesta.has("sessionToken"));
        assertEquals(null, this.userDao.findByEmail("pepe@pepe.com").get().getSessionToken());

        // Paso 2: código incorrecto, contraseña incorrecta y, por fin, todo correcto.
        String bueno = this.codigo(pepe.getSecretKey());
        String malo = String.format("%06d", (Integer.parseInt(bueno) + 1) % 1000000);
        this.server.perform(this.postLogin2FA("pepe@pepe.com", "Pepe1234!", malo)).andExpect(status().is(401));
        this.server.perform(this.postLogin2FA("pepe@pepe.com", "Otra1234!", bueno)).andExpect(status().is(401));
        String body = this.server.perform(this.postLogin2FA("pepe@pepe.com", "Pepe1234!", bueno))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();
        assertEquals(this.userDao.findByEmail("pepe@pepe.com").get().getSessionToken(),
                new JSONObject(body).getString("sessionToken"));
    }

    // ------------------------------------------------------------ AUXILIARES

    // Código de 6 dígitos que mostraría Google Authenticator ahora mismo.
    private String codigo(String secret) {
        return String.format("%06d", new GoogleAuthenticator().getTotpPassword(secret));
    }

    private RequestBuilder postVerify2FA(String sessionToken, String code) throws Exception {
        return MockMvcRequestBuilders.post("/users/verify2FACode")
                .param("sessionToken", sessionToken)
                .contentType("application/json")
                .content(new JSONObject().put("code", code).toString());
    }

    private RequestBuilder postLogin2FA(String email, String pwd, String code) throws Exception {
        return MockMvcRequestBuilders.post("/users/login2FA")
                .contentType("application/json")
                .content(new JSONObject().put("email", email).put("pwd", pwd).put("code", code).toString());
    }

    private RequestBuilder putRegisterCiudadano(String nombre, String email, String pwd1, String pwd2) {
        return this.putRegisterCiudadano(nombre, email, pwd1, pwd2, FIRMA);
    }

    private RequestBuilder putRegisterCiudadano(String nombre, String email, String pwd1, String pwd2,
                                                String firma) {
        JSONObject jso = new JSONObject()
                .put("nombre", nombre)
                .put("apellidos", "López")
                .put("email", email)
                .put("pwd1", pwd1)
                .put("pwd2", pwd2);
        if (firma != null)
            jso.put("firma", firma);
        return MockMvcRequestBuilders
                .put("/users/registerCiudadano")
                .contentType("application/json")
                .content(jso.toString());
    }

    // Crea un ciudadano con la cuenta ya confirmada.
    private User crearCiudadano(String nombre, String email, String pwd) {
        User user = new User(new RegistroCiudadanoRequest(nombre, "López", email, pwd, pwd, FIRMA));
        user.setPassword(this.passwordEncoder.encode(pwd));
        user.setHoraConfirmacion(LocalDateTime.now());
        return this.userDao.save(user);
    }

    // Da a Pepe un token de recuperación creado hace "minutos" minutos.
    private String darTokenRecuperacionAPepe(int minutos) {
        User pepe = this.userDao.findByEmail("pepe@pepe.com").get();
        String token = java.util.UUID.randomUUID().toString();
        pepe.setTokenRecuperacion(token);
        pepe.setHoraTokenRecuperacion(LocalDateTime.now().minusMinutes(minutos));
        this.userDao.save(pepe);
        return token;
    }

    private RequestBuilder postResetPassword(String token, String password, String confirmation) {
        return MockMvcRequestBuilders
                .post("/users/reset-password")
                .contentType("application/json")
                .content(new JSONObject()
                        .put("token", token)
                        .put("password", password)
                        .put("passwordConfirmation", confirmation).toString());
    }

    private RequestBuilder postRequestReset(String email) {
        return MockMvcRequestBuilders
                .post("/users/request-password-reset")
                .contentType("application/json")
                .content(new JSONObject().put("email", email).toString());
    }

    // Crea el token de confirmación de Ana, igual que hace el registro (Figura 640).
    private String crearTokenParaAna() {
        Token token = new Token();
        token.setUser(this.userDao.findByEmail("ana@ana.com").get());
        this.tokenDao.save(token);
        return token.getId();
    }

    private JSONObject registro(String email, String municipio, String pwd1, String pwd2,
                                double latitud, double longitud) {
        return new JSONObject()
                .put("nombre", "Luis")
                .put("apellidos", "García")
                .put("email", email.trim())
                .put("municipio", municipio)
                .put("latitud", latitud)
                .put("longitud", longitud)
                .put("pwd1", pwd1.trim())
                .put("pwd2", pwd2.trim());
    }

    private RequestBuilder putRegister(JSONObject jso) {
        return MockMvcRequestBuilders
                .put("/users/registerMunicipio")
                .contentType("application/json")
                .content(jso.toString());
    }

    private JSONObject login(String email, String pwd) throws Exception {
        JSONObject jso = new JSONObject()
                .put("email", email)
                .put("pwd", pwd);

        String body = this.server.perform(MockMvcRequestBuilders
                        .post("/users/login")
                        .contentType("application/json")
                        .content(jso.toString()))
                .andExpect(status().is(200))
                .andReturn().getResponse().getContentAsString();
        return new JSONObject(body);
    }

    private void crearUsuario(String nombre, String email, String pwd, boolean confirmado) {
        RegistroRequest registro = new RegistroRequest(nombre, "Pérez", email,
                "Ciudad Real", 38.98, -3.92, pwd, pwd);
        User user = new User(registro);
        user.setPassword(this.passwordEncoder.encode(pwd));
        if (confirmado)
            user.setHoraConfirmacion(LocalDateTime.now());
        this.userDao.save(user);
    }
}
