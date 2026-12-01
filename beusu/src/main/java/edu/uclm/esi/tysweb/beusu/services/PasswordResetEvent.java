package edu.uclm.esi.tysweb.beusu.services;

import edu.uclm.esi.tysweb.beusu.model.User;

// Aviso de que hay que enviar el correo de recuperación de contraseña a este usuario.
// Funciona igual que RegistrationConfirmationEvent y AccountConfirmedEvent.
public record PasswordResetEvent(User user) {
}
