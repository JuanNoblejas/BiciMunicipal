package edu.uclm.esi.tysweb.beusu.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

// Segundo paso del login con doble factor: correo, contraseña y el código de
// 6 dígitos de Google Authenticator.
public record Login2FARequest(String email, @JsonAlias({"pwd", "password"}) String pwd, String code) {
}
