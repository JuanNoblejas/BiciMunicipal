package edu.uclm.esi.tysweb.beusu.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record RegistroRequest(
        @JsonAlias("name") String nombre,
        @JsonAlias("surname") String apellidos,
        String email,
        @JsonAlias("municipality") String municipio,
        @JsonAlias("latitude") Double latitud,
        @JsonAlias("longitude") Double longitud,
        @JsonAlias({"password", "pwd1"}) String pwd1,
        @JsonAlias({"passwordConfirmation", "pwd2"}) String pwd2) {

    public boolean isPasswordConfirmationValid() {
        return pwd1 != null && pwd1.equals(pwd2);
    }
}
