package edu.uclm.esi.tysweb.beusu.dto;

// Código de 6 dígitos de Google Authenticator para confirmar la activación del
// doble factor. El usuario se identifica por su sesión, no por un email.
public record Verify2FARequest(String code) {
}
