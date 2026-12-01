package edu.uclm.esi.tysweb.beusu.services;

import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import edu.uclm.esi.tysweb.beusu.dao.TokenDao;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.Login2FARequest;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;
import edu.uclm.esi.tysweb.beusu.dto.PasswordResetRequest;
import edu.uclm.esi.tysweb.beusu.dto.NewPasswordRequest;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.model.Token;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

@Service
public class UserService {
    // Tamaño máximo de la imagen de la firma (200 KB; una firma normal ocupa unos 10 KB).
    private static final int TAMANO_MAXIMO_FIRMA = 200_000;

    private final UserDao userDao;
    private final TokenDao tokenDao;
    private final IdeeClient idee;
    private final GoogleAuthClient googleAuth;
    // Los correos se envían con eventos que escucha EmailService.
    private final ApplicationEventPublisher eventPublisher;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final int sessionExpiryMinutes;
    private final int tokenExpiryMinutes;
    // RN-CUE-04: caducidad propia del token de recuperación de contraseña.
    private final int recoveryExpiryMinutes;

    public UserService(UserDao userDao, TokenDao tokenDao, IdeeClient idee, GoogleAuthClient googleAuth,
                       ApplicationEventPublisher eventPublisher,
                       @org.springframework.beans.factory.annotation.Value("${token.sesion.caducidad.minutos:1440}")
                       int sessionExpiryMinutes,
                       @org.springframework.beans.factory.annotation.Value("${token.cuenta.caducidad.minutos:1440}")
                       int tokenExpiryMinutes,
                       @org.springframework.beans.factory.annotation.Value("${token.recuperacion.caducidad.minutos:30}")
                       int recoveryExpiryMinutes) {
        this.userDao = userDao;
        this.tokenDao = tokenDao;
        this.idee = idee;
        this.googleAuth = googleAuth;
        this.eventPublisher = eventPublisher;
        this.sessionExpiryMinutes = sessionExpiryMinutes;
        this.tokenExpiryMinutes = tokenExpiryMinutes;
        this.recoveryExpiryMinutes = recoveryExpiryMinutes;
    }

    // Figura 640: crea la cuenta, guarda el token y envía el correo como una operación atómica.
    // Caso de uso Registro del empleado de ayuntamiento (enunciado 6.1.1).
    @Transactional
    public void registerMunicipio(RegistroRequest request) {
        validateRegistration(request);
        User existing = comprobarCuentaActiva(request.email());
        // Escenario alternativo 3 del Registro: si el municipio no existe, 404.
        if (!idee.existe(request.municipio())) {
            throw error(HttpStatus.NOT_FOUND, "El municipio no existe en IDEE");
        }
        sustituirCuentaNoActiva(existing);
        guardarCuentaPendiente(new User(request), request.pwd1());
    }

    // Caso de uso Registro del ciudadano (enunciado 6.2.1): igual que el del
    // empleado, pero sin municipio y, por tanto, sin consultar a idee.es.
    @Transactional
    public void registerCiudadano(RegistroCiudadanoRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "Todos los campos son obligatorios");
        }
        validarDatosComunes(request.nombre(), request.apellidos(), request.email(),
                request.pwd1(), request.pwd2());
        byte[] firma = leerFirma(request.firma());
        User existing = comprobarCuentaActiva(request.email());
        sustituirCuentaNoActiva(existing);
        User user = new User(request);
        user.setFirma(firma);
        guardarCuentaPendiente(user, request.pwd1());
    }

    // La firma del canvas llega como "data:image/png;base64,...". Se comprueba que
    // de verdad es una imagen PNG y que no es demasiado grande, y se devuelven sus
    // bytes para guardarlos en la base de datos.
    private byte[] leerFirma(String firma) {
        String prefijo = "data:image/png;base64,";
        if (blank(firma) || !firma.startsWith(prefijo)) {
            throw error(HttpStatus.BAD_REQUEST, "La firma es obligatoria: firma en el recuadro");
        }
        byte[] png;
        try {
            png = Base64.getDecoder().decode(firma.substring(prefijo.length()));
        } catch (IllegalArgumentException e) {
            throw error(HttpStatus.BAD_REQUEST, "La firma no es una imagen válida");
        }
        // Todo fichero PNG empieza por los bytes 0x89 'P' 'N' 'G'.
        if (png.length < 8 || png[0] != (byte) 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') {
            throw error(HttpStatus.BAD_REQUEST, "La firma no es una imagen válida");
        }
        if (png.length > TAMANO_MAXIMO_FIRMA) {
            throw error(HttpStatus.BAD_REQUEST, "La firma ocupa demasiado");
        }
        return png;
    }

    // Firma del ciudadano que ha iniciado sesión (se muestra cada vez que entra).
    public byte[] getFirma(String sessionToken) {
        User user = validateSession(sessionToken);
        if (user.getFirma() == null) {
            throw error(HttpStatus.NOT_FOUND, "Esta cuenta no tiene firma");
        }
        return user.getFirma();
    }

    // Registro, paso 2 / escenario alternativo 2: si ya hay una cuenta activa con
    // ese correo, 409. Si hay una cuenta todavía no activa, se devuelve.
    private User comprobarCuentaActiva(String email) {
        User existing = userDao.findByEmail(email.trim().toLowerCase()).orElse(null);
        if (existing != null && existing.isConfirmado()) {
            throw error(HttpStatus.CONFLICT, "Ya existe un usuario con ese email");
        }
        return existing;
    }

    // Escenario alternativo 1 / RN-CUE-05: la cuenta no activa se elimina, con sus
    // tokens, para que toda su información se sustituya por la del nuevo registro.
    private void sustituirCuentaNoActiva(User existing) {
        if (existing != null) {
            tokenDao.deleteByUser(existing);
            userDao.delete(existing);
            // Se borra ya en la BD para poder insertar después el mismo email.
            userDao.flush();
        }
    }

    // Registro, pasos 4 y 5 (libro, Figura 640): guardar la cuenta pendiente de
    // confirmación, generar su token y enviar el correo.
    private void guardarCuentaPendiente(User user, String pwd) {
        user.setPassword(passwordEncoder.encode(pwd));
        user = userDao.save(user);

        Token token = new Token();
        token.setUser(user);
        tokenDao.save(token);

        // El correo se envía después del commit y en segundo plano. Así un
        // problema del proveedor de correo no deshace el registro.
        eventPublisher.publishEvent(new RegistrationConfirmationEvent(user, token));
    }

    // Devuelve el usuario para que el controlador sepa a qué frontend redirigir
    // (feayto si es empleado, feusu si es ciudadano).
    @Transactional
    public User confirmAccount(String token) {
        Token accountToken = tokenDao.findById(token)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND,
                        "No se encuentra el token; inicia de nuevo el proceso de creación de cuenta"));
        if (System.currentTimeMillis() - accountToken.getTime()
                > tokenExpiryMinutes * 60_000L) {
            throw error(HttpStatus.GONE,
                    "El token ha caducado; inicia de nuevo el proceso de creación de cuenta");
        }
        User user = accountToken.getUser();
        if (user.isConfirmado()) {
            throw error(HttpStatus.CONFLICT, "La cuenta ya está confirmada");
        }
        user.setHoraConfirmacion(LocalDateTime.now());
        userDao.save(user);
        tokenDao.delete(accountToken);
        eventPublisher.publishEvent(new AccountConfirmedEvent(user));
        return user;
    }

    // Caso de uso Solicitar nueva contraseña.
    // - Solo se genera el token si el correo corresponde a una cuenta activa.
    // - Si ya había una solicitud, el token nuevo sustituye al anterior, que deja
    //   de valer (escenario alternativo 2).
    // - Pase lo que pase, el controlador responde siempre lo mismo (RC-SEC-03).
    @Transactional
    public void requestPasswordReset(PasswordResetRequest request) {
        if (request == null || blank(request.email())) {
            throw error(HttpStatus.BAD_REQUEST, "El email es obligatorio");
        }
        userDao.findByEmail(request.email().trim().toLowerCase()).ifPresent(user -> {
            if (user.isConfirmado()) {
                user.setTokenRecuperacion(UUID.randomUUID().toString());
                user.setHoraTokenRecuperacion(LocalDateTime.now());
                userDao.save(user);
                // El correo se envía después de guardar y en segundo plano.
                eventPublisher.publishEvent(new PasswordResetEvent(user));
            }
        });
    }

    // Crear nueva contraseña, pasos 1 y 2: el usuario pulsa el enlace del correo y
    // beusu comprueba el token antes de redirigir a la página de feayto o feusu.
    public User checkPasswordResetToken(String token) {
        return findUserByRecoveryToken(token);
    }

    // Crear nueva contraseña, pasos 4 y 5: se guarda la nueva contraseña cifrada.
    public void resetPassword(NewPasswordRequest request) {
        if (request == null || blank(request.password()) || blank(request.passwordConfirmation())) {
            throw error(HttpStatus.BAD_REQUEST, "Escribe la nueva contraseña y su confirmación");
        }
        if (!request.password().equals(request.passwordConfirmation())) {
            throw error(HttpStatus.BAD_REQUEST, "Las contraseñas no coinciden");
        }
        if (!validPassword(request.password())) {
            throw error(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres, una mayúscula, "
                    + "una minúscula, un número y un símbolo");
        }
        User user = findUserByRecoveryToken(request.token());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setTokenRecuperacion(null);
        user.setHoraTokenRecuperacion(null);
        user.setSessionToken(null);
        user.setHoraSessionToken(null);
        userDao.save(user);
    }

    // Doble factor, activar (paso 1). Solo lo puede pedir el propio usuario con su
    // sesión iniciada (antes bastaba con un email: cualquiera podía activarlo en
    // una cuenta ajena). Se genera un secreto nuevo, pero el 2FA no queda activo
    // hasta que el usuario demuestre que lo ha guardado en su app (paso 2).
    public String activar2FA(String sessionToken) {
        User user = validateSession(sessionToken);
        String secret = googleAuth.createCredentials();
        user.setSecretKey(secret);
        user.setFa2Activated(false);
        userDao.save(user);
        return googleAuth.getOtpAuthURL(secret, user.getEmail());
    }

    // Doble factor, activar (paso 2): el usuario escribe el código de 6 dígitos
    // que le da Google Authenticator. Si es correcto, el 2FA queda activado.
    public void confirmar2FA(String sessionToken, Verify2FARequest data) {
        User user = validateSession(sessionToken);
        if (data == null || blank(data.code())) {
            throw error(HttpStatus.BAD_REQUEST, "Escribe el código de 6 dígitos");
        }
        if (user.getSecretKey() == null) {
            throw error(HttpStatus.CONFLICT, "Primero hay que pedir la activación del doble factor");
        }
        if (!googleAuth.authorize(user.getSecretKey(), data.code())) {
            throw error(HttpStatus.BAD_REQUEST, "El código no es correcto; comprueba la hora del móvil y vuelve a probar");
        }
        user.setFa2Activated(true);
        userDao.save(user);
    }

    // Login con doble factor (segundo paso): se vuelven a comprobar correo y
    // contraseña y, además, el código de Google Authenticator. Solo entonces se
    // crea la sesión.
    public User login2FA(Login2FARequest request) {
        if (request == null || blank(request.code())) {
            throw error(HttpStatus.BAD_REQUEST, "Escribe el código de 6 dígitos");
        }
        User user = comprobarCredenciales(request.email(), request.pwd());
        if (!user.isFa2Activated()) {
            throw error(HttpStatus.BAD_REQUEST, "Esta cuenta no tiene el doble factor activado");
        }
        if (!googleAuth.authorize(user.getSecretKey(), request.code())) {
            throw error(HttpStatus.UNAUTHORIZED, "Código de verificación incorrecto");
        }
        return iniciarSesion(user);
    }

    // Login. Si la cuenta tiene el doble factor activado, NO se crea la sesión:
    // se devuelve el usuario tal cual y el controlador responde que falta el
    // código (segundo paso: login2FA).
    public User login(LoginRequest request) {
        if (request == null) {
            throw error(HttpStatus.BAD_REQUEST, "Email y contraseña son obligatorios");
        }
        User user = comprobarCredenciales(request.email(), request.pwd());
        if (user.isFa2Activated()) {
            return user;
        }
        return iniciarSesion(user);
    }

    // Correo y contraseña correctos (BCrypt) y cuenta confirmada.
    private User comprobarCredenciales(String email, String pwd) {
        if (blank(email) || blank(pwd)) {
            throw error(HttpStatus.BAD_REQUEST, "Email y contraseña son obligatorios");
        }
        User user = userDao.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas"));
        if (!passwordEncoder.matches(pwd, user.getPassword())) {
            throw error(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas");
        }
        if (!user.isConfirmado()) {
            throw error(HttpStatus.FORBIDDEN, "La cuenta no está confirmada");
        }
        return user;
    }

    // Crea el token de sesión (RT-AUT-01).
    private User iniciarSesion(User user) {
        user.setSessionToken(UUID.randomUUID().toString());
        user.setHoraSessionToken(LocalDateTime.now());
        return userDao.save(user);
    }

    public User validateSession(String token) {
        if (blank(token)) {
            throw error(HttpStatus.UNAUTHORIZED, "Sesión no válida");
        }

        User user = userDao.findBySessionToken(token)
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Sesión no válida"));
        if (!user.isConfirmado()) {
            throw error(HttpStatus.FORBIDDEN, "La cuenta no está confirmada");
        }
        if (user.getHoraSessionToken() == null
                || user.getHoraSessionToken().plusMinutes(sessionExpiryMinutes)
                .isBefore(LocalDateTime.now())) {
            user.setSessionToken(null);
            user.setHoraSessionToken(null);
            userDao.save(user);
            throw error(HttpStatus.UNAUTHORIZED, "Token caducado");
        }
        return user;
    }

    public void logout(String token) {
        if (blank(token)) {
            return;
        }
        userDao.findBySessionToken(token).ifPresent(user -> {
            user.setSessionToken(null);
            user.setHoraSessionToken(null);
            userDao.save(user);
        });
    }

    // Busca al usuario dueño del token de recuperación y comprueba que no ha caducado.
    // Escenario alternativo: si el token no existe o ha caducado se responde lo mismo,
    // sin revelar cuál de las dos cosas ha pasado (como el libro en la Figura 644).
    private User findUserByRecoveryToken(String token) {
        if (blank(token)) {
            throw error(HttpStatus.NOT_FOUND, "El enlace no existe o ha caducado");
        }
        User user = userDao.findByTokenRecuperacion(token)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "El enlace no existe o ha caducado"));
        if (user.getHoraTokenRecuperacion() == null
                || user.getHoraTokenRecuperacion().plusMinutes(recoveryExpiryMinutes)
                .isBefore(LocalDateTime.now())) {
            throw error(HttpStatus.NOT_FOUND, "El enlace no existe o ha caducado");
        }
        return user;
    }

    // Pago del alta del ciudadano (libro, Figura 651): guardamos el id del pago
    // que nos ha dado Stripe para poder comprobarlo después en confirm.
    public void guardarIdPago(User user, String idPago) {
        user.setIdPago(idPago);
        userDao.save(user);
    }

    // Pago del alta del ciudadano confirmado (libro, Figura 666, addMatches).
    public void confirmarPago(User user) {
        user.setHoraPago(LocalDateTime.now());
        userDao.save(user);
    }

    private User findUser(String email) {
        if (email == null || email.isBlank()) {
            throw error(HttpStatus.BAD_REQUEST, "El email es obligatorio");
        }
        return userDao.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    // Validación de los datos del registro (libro, Figuras 334 y 335; requisitos de
    // contraseña y coordenadas de los apuntes de clase). Cada comprobación lanza su
    // propio mensaje para que el frontend pueda mostrar qué está mal.
    // Empleado: además de los datos comunes, municipio y coordenadas.
    private void validateRegistration(RegistroRequest request) {
        if (request == null || blank(request.municipio())
                || request.latitud() == null || request.longitud() == null) {
            throw error(HttpStatus.BAD_REQUEST, "Todos los campos son obligatorios");
        }
        validarDatosComunes(request.nombre(), request.apellidos(), request.email(),
                request.pwd1(), request.pwd2());
        if (request.latitud() < -90 || request.latitud() > 90
                || request.longitud() < -180 || request.longitud() > 180) {
            throw error(HttpStatus.BAD_REQUEST,
                    "La latitud debe estar entre -90 y 90 y la longitud entre -180 y 180");
        }
    }

    // Datos que tienen que comprobarse tanto en el registro del empleado como
    // en el del ciudadano.
    private void validarDatosComunes(String nombre, String apellidos, String email,
                                     String pwd1, String pwd2) {
        if (blank(nombre) || blank(apellidos) || blank(email) || blank(pwd1) || blank(pwd2)) {
            throw error(HttpStatus.BAD_REQUEST, "Todos los campos son obligatorios");
        }
        if (!validEmail(email.trim())) {
            throw error(HttpStatus.BAD_REQUEST, "El correo electrónico no es válido");
        }
        if (!pwd1.equals(pwd2)) {
            throw error(HttpStatus.BAD_REQUEST, "Las contraseñas no coinciden");
        }
        if (!validPassword(pwd1)) {
            throw error(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres, una mayúscula, "
                    + "una minúscula, un número y un símbolo");
        }
    }

    // Expresión regular sencilla para comprobar el formato del correo
    // (libro, Figura 329: algo antes y después de la arroba y un dominio con punto).
    private boolean validEmail(String email) {
        return email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private boolean validPassword(String password) {
        return password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s]).{8,}$");
    }

    private ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }
}
