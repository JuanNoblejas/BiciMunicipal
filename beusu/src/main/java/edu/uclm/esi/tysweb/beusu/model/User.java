package edu.uclm.esi.tysweb.beusu.model;

import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    private String id;

    private String nombre;
    private String apellidos;

    @Column(nullable = false, unique = true)
    private String email;

    // municipio, latitud y longitud valen null en los ciudadanos (RN-CIU-01).
    private String municipio;
    private Double latitud;
    private Double longitud;
    private String password;
    private String tokenCreacion;
    private LocalDateTime horaCreacion;
    // Equivale a validationDate del libro: null mientras la cuenta está pendiente.
    @Column(name = "hora_confirmacion")
    private LocalDateTime validationDate;
    private String tokenRecuperacion;
    private LocalDateTime horaTokenRecuperacion;
    private String secretKey;
    private boolean fa2Activated;
    @Column(length = 36, unique = true)
    private String sessionToken;
    private LocalDateTime horaSessionToken;
    // Pago único de 100 euros del alta del ciudadano (RN-CIU-02):
    // idPago es el identificador del pago en Stripe y horaPago, cuándo se confirmó.
    private String idPago;
    private LocalDateTime horaPago;
    // Firma del ciudadano, hecha en un canvas al registrarse. Se guarda la imagen
    // PNG tal cual (bytes) en una columna BLOB. No se envía en el JSON del
    // usuario: se pide aparte con GET /users/firma.
    @Lob
    @JsonIgnore
    private byte[] firma;

    protected User() {
    }

    public byte[] getFirma() { return firma; }
    public void setFirma(byte[] firma) { this.firma = firma; }

    // Constructor para el registro de un ciudadano: sin municipio ni coordenadas.
    public User(RegistroCiudadanoRequest registro) {
        this.id = UUID.randomUUID().toString();
        this.nombre = registro.nombre().trim();
        this.apellidos = registro.apellidos().trim();
        this.email = registro.email().trim().toLowerCase();
        this.horaCreacion = LocalDateTime.now();
    }

    public User(RegistroRequest registro) {
        this.id = UUID.randomUUID().toString();
        this.nombre = registro.nombre().trim();
        this.apellidos = registro.apellidos().trim();
        this.email = registro.email().trim().toLowerCase();
        this.municipio = registro.municipio().trim();
        this.latitud = registro.latitud();
        this.longitud = registro.longitud();
        this.horaCreacion = LocalDateTime.now();
        this.validationDate = null;
        this.tokenCreacion = null;
        this.secretKey = null;
        this.fa2Activated = false;
    }

    public String getId() { return id; }
    public String getNombre() { return nombre; }
    public String getApellidos() { return apellidos; }
    public String getEmail() { return email; }
    public String getMunicipio() { return municipio; }
    public Double getLatitud() { return latitud; }
    public Double getLongitud() { return longitud; }
    @JsonIgnore
    public String getPassword() { return password; }
    @JsonIgnore
    public String getPwd() { return password; }
    @JsonIgnore
    public String getTokenCreacion() { return tokenCreacion; }
    public LocalDateTime getHoraCreacion() { return horaCreacion; }
    public LocalDateTime getHoraConfirmacion() { return validationDate; }
    public LocalDateTime getValidationDate() { return validationDate; }
    @JsonIgnore
    public String getTokenRecuperacion() { return tokenRecuperacion; }
    public LocalDateTime getHoraTokenRecuperacion() { return horaTokenRecuperacion; }
    @JsonIgnore
    public String getSecretKey() { return secretKey; }
    public boolean isFa2Activated() { return fa2Activated; }
    public String getSessionToken() { return sessionToken; }
    public LocalDateTime getHoraSessionToken() { return horaSessionToken; }
    public String getUserName() { return nombre; }
    public boolean isConfirmado() { return validationDate != null; }

    public Boolean getActivo() {
        return validationDate != null;
    }

    // Un ciudadano es un usuario sin municipio (RN-CIU-01).
    public boolean isCiudadano() { return municipio == null; }

    // RN-ALQ-02: bealquileres preguntará esto antes de dejar alquilar.
    public boolean isPagado() { return horaPago != null; }

    @JsonIgnore
    public String getIdPago() { return idPago; }
    public LocalDateTime getHoraPago() { return horaPago; }
    public void setIdPago(String idPago) { this.idPago = idPago; }
    public void setHoraPago(LocalDateTime horaPago) { this.horaPago = horaPago; }

    public void setPassword(String password) { this.password = password; }
    public void setTokenCreacion(String tokenCreacion) { this.tokenCreacion = tokenCreacion; }
    public void setSecretKey(String secretKey) { this.secretKey = secretKey; }
    public void setFa2Activated(boolean fa2Activated) { this.fa2Activated = fa2Activated; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
    public void setHoraSessionToken(LocalDateTime horaSessionToken) {
        this.horaSessionToken = horaSessionToken;
    }
    public void setHoraConfirmacion(LocalDateTime horaConfirmacion) {
        this.validationDate = horaConfirmacion;
    }
    public void setHoraCreacion(LocalDateTime horaCreacion) {
        this.horaCreacion = horaCreacion;
    }
    public void setTokenRecuperacion(String tokenRecuperacion) {
        this.tokenRecuperacion = tokenRecuperacion;
    }
    public void setHoraTokenRecuperacion(LocalDateTime horaTokenRecuperacion) {
        this.horaTokenRecuperacion = horaTokenRecuperacion;
    }
}
