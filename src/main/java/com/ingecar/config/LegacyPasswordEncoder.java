package com.ingecar.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Codificador compatible con las contraseñas históricas en texto plano.
 *
 * - Nuevas contraseñas: BCrypt con prefijo {bcrypt}.
 * - Contraseñas antiguas: se comparan tal cual y Spring Security las
 *   reemplaza por BCrypt después de un inicio de sesión exitoso.
 */
@Component
public class LegacyPasswordEncoder implements PasswordEncoder {

    private static final String BCRYPT_ID = "{bcrypt}";
    private static final String NOOP_ID = "{noop}";

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence rawPassword) {
        return BCRYPT_ID + bcrypt.encode(rawPassword);
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (rawPassword == null || encodedPassword == null) {
            return false;
        }
        if (encodedPassword.startsWith(BCRYPT_ID)) {
            return bcrypt.matches(rawPassword, encodedPassword.substring(BCRYPT_ID.length()));
        }
        if (encodedPassword.startsWith(NOOP_ID)) {
            return encodedPassword.substring(NOOP_ID.length()).contentEquals(rawPassword);
        }
        if (encodedPassword.startsWith("$2a$")
                || encodedPassword.startsWith("$2b$")
                || encodedPassword.startsWith("$2y$")) {
            return bcrypt.matches(rawPassword, encodedPassword);
        }
        // Contraseña heredada en texto plano
        return encodedPassword.contentEquals(rawPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        return encodedPassword == null || !encodedPassword.startsWith(BCRYPT_ID);
    }
}
