package edu.uclm.esi.tysweb.bealquileres.dto;

// Datos del usuario que devuelve beusu en /users/validateSession.
// - municipio, latitud y longitud: solo los tienen los empleados de ayuntamiento.
// - ciudadano y pagado: para el caso de uso Alquilar (RN-ALQ-02).
public record UserSessionDto(
        String sessionToken,
        String userName,
        String nombre,
        String apellidos,
        String email,
        String municipio,
        Double latitud,
        Double longitud,
        boolean ciudadano,
        boolean pagado) {
}
