package edu.uclm.esi.tysweb.beusu.services;

import com.warrenstrange.googleauth.GoogleAuthenticator;
import com.warrenstrange.googleauth.GoogleAuthenticatorKey;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
public class GoogleAuthClient {
    private static final String ISSUER = "BiciMunicipal";
    private final GoogleAuthenticator gAuth = new GoogleAuthenticator();

    public String createCredentials() {
        GoogleAuthenticatorKey key = gAuth.createCredentials();
        return key.getKey();
    }

    // URL que se convierte en el QR que escanea Google Authenticator. Lleva el
    // correo del usuario para que en la app se vea de qué cuenta es el código.
    public String getOtpAuthURL(String key, String email) {
        String cuenta = URLEncoder.encode(ISSUER + ":" + email, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/" + cuenta + "?secret=" + key + "&issuer=" + ISSUER;
    }

    public boolean authorize(String secret, String code) {
        if (secret == null || code == null || !code.matches("\\d{6}")) {
            return false;
        }
        return gAuth.authorize(secret, Integer.parseInt(code));
    }
}
