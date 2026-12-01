package edu.uclm.esi.tysweb.beusu.http;

import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.Login2FARequest;
import edu.uclm.esi.tysweb.beusu.dto.SegundoFactorDto;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;
import edu.uclm.esi.tysweb.beusu.dto.PasswordResetRequest;
import edu.uclm.esi.tysweb.beusu.dto.NewPasswordRequest;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.services.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping({"/users", "/api/users"})
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:4300"},
        allowCredentials = "true")
public class UserController {
    private final UserService service;
    private final String frontendLoginUrl;
    private final String frontendUrl;
    // Frontend del ciudadano (feusu): los enlaces de sus correos llevan allí.
    private final String frontendCiudadanoUrl;

    public UserController(UserService service,
                          @Value("${beusu.frontend-login-url:http://localhost:4200/login}")
                          String frontendLoginUrl,
                          @Value("${beusu.frontend-url:http://localhost:4200}")
                          String frontendUrl,
                          @Value("${beusu.frontend-ciudadano-url:http://localhost:4300}")
                          String frontendCiudadanoUrl) {
        this.service = service;
        this.frontendLoginUrl = frontendLoginUrl;
        this.frontendUrl = frontendUrl;
        this.frontendCiudadanoUrl = frontendCiudadanoUrl;
    }

    @PutMapping("/registerMunicipio")
    public ResponseEntity<Void> registerMunicipio(@RequestBody RegistroRequest body) {
        service.registerMunicipio(body);
        return ResponseEntity.ok().build();
    }

    // Caso de uso Registro del ciudadano (enunciado 6.2.1).
    @PutMapping("/registerCiudadano")
    public ResponseEntity<Void> registerCiudadano(@RequestBody RegistroCiudadanoRequest body) {
        service.registerCiudadano(body);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/confirm/{tokenId}") // validar data
    public void confirmAccount(@PathVariable String tokenId,
                               HttpServletResponse response) throws IOException {
        User user = service.confirmAccount(tokenId);
        if (user.isCiudadano())
            response.sendRedirect(frontendCiudadanoUrl + "/login");
        else
            response.sendRedirect(frontendLoginUrl);
    }

    @PostMapping("/request-password-reset")
    public ResponseEntity<Void> requestPasswordReset(@RequestBody PasswordResetRequest body) {
        service.requestPasswordReset(body);
        return ResponseEntity.noContent().build();
    }

    // Enlace del correo de recuperación (Crear nueva contraseña, pasos 1 a 3).
    // beusu valida el token y redirige el navegador a la página de cambio de
    // contraseña de feayto (como el confirm del libro, Figura 647).
    // Si el token no existe o ha caducado, redirige con ?error para que el
    // frontend informe de forma conjunta.
    @GetMapping("/reset-password/{token}")
    public void checkPasswordResetToken(@PathVariable String token,
                                        HttpServletResponse response) throws IOException {
        String page = "/crear-nueva-contrasena";
        try {
            User user = service.checkPasswordResetToken(token);
            String frontend = user.isCiudadano() ? frontendCiudadanoUrl : frontendUrl;
            response.sendRedirect(frontend + page + "?token=" + token);
        } catch (ResponseStatusException e) {
            // Con un token que no vale no sabemos de quién es: se usa feayto.
            response.sendRedirect(frontendUrl + page + "?error=token");
        }
    }

    // Crear nueva contraseña, paso 5: el frontend envía la nueva contraseña.
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@RequestBody NewPasswordRequest body) {
        service.resetPassword(body);
        return ResponseEntity.noContent().build();
    }

    // Firma del ciudadano (imagen PNG guardada al registrarse). feusu la muestra
    // cada vez que el ciudadano inicia sesión.
    @GetMapping("/firma")
    public ResponseEntity<byte[]> firma(@RequestParam(required = false) String sessionToken,
                                        HttpServletRequest request) {
        byte[] png = service.getFirma(sessionTokenOrCookie(sessionToken, request));
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(png);
    }

    // Doble factor, activar (paso 1): devuelve la URL otpauth:// que el frontend
    // convierte en el QR para Google Authenticator. Exige sesión.
    @PostMapping("/activate2FA")
    public String activate2FA(@RequestParam(required = false) String sessionToken,
                              HttpServletRequest request) {
        return service.activar2FA(sessionTokenOrCookie(sessionToken, request));
    }

    // Doble factor, activar (paso 2): el código de la app confirma la activación.
    @PostMapping("/verify2FACode")
    public ResponseEntity<Void> verify2FACode(@RequestParam(required = false) String sessionToken,
                                              @RequestBody(required = false) Verify2FARequest body,
                                              HttpServletRequest request) {
        service.confirmar2FA(sessionTokenOrCookie(sessionToken, request), body);
        return ResponseEntity.noContent().build();
    }

    // Login. Con el doble factor activado todavía no hay sesión: se responde
    // {requiere2FA: true} y el frontend pide el código (login2FA).
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest body) {
        User user = service.login(body);
        if (user.isFa2Activated())
            return ResponseEntity.ok(new SegundoFactorDto(true, user.getEmail()));
        return conSesion(user);
    }

    // Login con doble factor (segundo paso): correo, contraseña y código.
    @PostMapping("/login2FA")
    public ResponseEntity<User> login2FA(@RequestBody(required = false) Login2FARequest body) {
        return conSesion(service.login2FA(body));
    }

    // Respuesta de un login correcto: el usuario y las cookies de la sesión.
    private ResponseEntity<User> conSesion(User user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("sessionToken", user.getSessionToken()).toString())
                .header(HttpHeaders.SET_COOKIE, cookie("nombre", user.getUserName()).toString())
                .body(user);
    }

    @GetMapping("/validateSession")
    public User validateSession(@RequestParam(required = false) String sessionToken,
                                HttpServletRequest request) {
        return service.validateSession(sessionTokenOrCookie(sessionToken, request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestParam(required = false) String sessionToken,
                                       HttpServletRequest request) {
        service.logout(sessionTokenOrCookie(sessionToken, request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, expiredCookie("sessionToken").toString())
                .header(HttpHeaders.SET_COOKIE, expiredCookie("nombre").toString())
                .build();
    }

    private String sessionTokenOrCookie(String parameter, HttpServletRequest request) {
        if (parameter != null && !parameter.isBlank()) {
            return parameter;
        }
        if (request.getCookies() == null) {
            return null;
        }
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if ("sessionToken".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    // El valor se codifica: una cookie no puede llevar espacios ni tildes, y un
    // nombre como "Juan Francisco" provocaba un error 500 en el login.
    private ResponseCookie cookie(String name, String value) {
        String codificado = URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseCookie.from(name, codificado)
                .path("/")
                .sameSite("Lax")
                .build();
    }

    private ResponseCookie expiredCookie(String name) {
        return ResponseCookie.from(name, "")
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();
    }
}
