package edu.uclm.esi.tysweb.beusu.services;

import edu.uclm.esi.tysweb.beusu.model.Token;
import edu.uclm.esi.tysweb.beusu.model.User;

public record RegistrationConfirmationEvent(User user, Token token) {
}
