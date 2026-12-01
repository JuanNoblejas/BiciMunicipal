package edu.uclm.esi.tysweb.beusu.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record LoginRequest(String email, @JsonAlias({"pwd", "password"}) String pwd) {
}
