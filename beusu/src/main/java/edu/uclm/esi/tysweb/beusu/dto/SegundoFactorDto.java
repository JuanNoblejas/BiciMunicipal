package edu.uclm.esi.tysweb.beusu.dto;

// Respuesta del login cuando la contraseña es correcta pero la cuenta tiene el
// doble factor activado: todavía no hay sesión, falta el código.
public record SegundoFactorDto(boolean requiere2FA, String email) {
}
