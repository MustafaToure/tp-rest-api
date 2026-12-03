package sn.isep.tprest.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import sn.isep.tprest.dto.LoginRequest;
import sn.isep.tprest.dto.LoginResponse;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.AuthenticationFailedException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

import java.util.Optional;

@Service
public class AuthService {

    static final String BAD_CREDENTIALS = "Email ou mot de passe incorrect";

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.dummyHash = encoder.encode("mot-de-passe-factice-timing");   // egalise le temps de reponse
    }

    public LoginResponse login(LoginRequest r) {
        FieldErrors e = new FieldErrors();
        if (r.email() == null) e.add("email", "L'email est obligatoire");
        if (r.password() == null) e.add("password", "Le mot de passe est obligatoire");
        e.throwIfAny();

        Optional<User> user = users.findByEmail(Validation.normalizeEmail(r.email()));
        boolean fits = Validation.fitsBcrypt(r.password());
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = fits && encoder.matches(r.password(), hash);

        // Meme message et meme statut pour "email inconnu" et "mauvais mot de passe".
        if (user.isEmpty() || !matches) {
            throw new AuthenticationFailedException(BAD_CREDENTIALS);
        }
        return new LoginResponse(jwt.generateToken(user.get().getId()), "Bearer", jwt.getTtlSeconds());
    }
}
