package com.manuelceron.pedidos.infrastructure.security;

import com.manuelceron.pedidos.domain.model.Rol;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Register and login. Authentication is a technical concern, so it lives in infrastructure:
 * the order domain only receives who is acting (id + role), taken from the token.
 */
@RestController
@RequestMapping("/auth")
class AuthController {

    private final UsuarioJpaRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration duracionToken;
    private final String hashFalso;

    AuthController(UsuarioJpaRepository usuarios, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder, Clock clock,
                   @Value("${app.jwt.duracion}") Duration duracionToken) {
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.duracionToken = duracionToken;
        // checked when the email does not exist, so an unknown email answers as slowly as a wrong password
        this.hashFalso = passwordEncoder.encode("contraseña-que-nadie-usa");
    }

    // BCrypt only reads the first 72 bytes of a password, hence the max
    record RegistroRequest(@NotBlank @Email @Size(max = 254) String email,
                           @NotBlank @Size(min = 8, max = 72) String password,
                           @NotNull Rol rol) {
    }

    record UsuarioResponse(UUID id, String email, Rol rol) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank @Size(max = 72) String password) {
    }

    record TokenResponse(String token, String tipo, long expiraEnSegundos) {
    }

    // shortcut: anyone can sign up as RESTAURANTE; a real product would verify restaurants before activating them
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    UsuarioResponse registrar(@Valid @RequestBody RegistroRequest req) {
        UsuarioJpaEntity usuario = new UsuarioJpaEntity(normalizar(req.email()),
                passwordEncoder.encode(req.password()), req.rol(), clock.instant());
        try {
            // the UNIQUE constraint decides, so two simultaneous sign-ups with one email cannot both win
            usuarios.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException e) {
            throw error(HttpStatus.CONFLICT, "Ese email ya está registrado", e);
        }
        return new UsuarioResponse(usuario.id, usuario.email, usuario.rol);
    }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest req) {
        Optional<UsuarioJpaEntity> usuario = usuarios.findByEmail(normalizar(req.email()));
        boolean claveCorrecta = passwordEncoder.matches(req.password(), usuario.map(u -> u.passwordHash).orElse(hashFalso));
        // one message for both cases, so the answer does not reveal which emails exist
        if (usuario.isEmpty() || !claveCorrecta) throw error(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos", null);

        Instant ahora = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.get().id.toString())
                .claim("rol", usuario.get().rol.name())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(duracionToken))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new TokenResponse(token, "Bearer", duracionToken.toSeconds());
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ErrorResponseException error(HttpStatus status, String detalle, Throwable causa) {
        return new ErrorResponseException(status, ProblemDetail.forStatusAndDetail(status, detalle), causa);
    }
}
