package edu.uclm.esi.tysweb.beusu.dto;

public record NewPasswordRequest(String token, String password, String passwordConfirmation) {
}
