package edu.uclm.esi.tysweb.beusu.dto;

// Datos del registro de un ciudadano (enunciado 6.2.1): igual que el del empleado,
// pero sin municipio ni coordenadas (RN-CIU-01).
// "firma" es la firma hecha en un canvas, como imagen PNG en formato data URL
// ("data:image/png;base64,...").
public record RegistroCiudadanoRequest(
        String nombre,
        String apellidos,
        String email,
        String pwd1,
        String pwd2,
        String firma) {
}
