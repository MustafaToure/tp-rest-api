package sn.isep.tprest.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UserCreateRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.dto.UserUpdateRequest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.ConflictException;
import sn.isep.tprest.exception.NotFoundException;
import sn.isep.tprest.repository.UserRepository;

import java.util.List;

@Service
public class UserService {

    static final String EMAIL_TAKEN = "Cet email est déjà utilisé";

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return users.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(load(id));
    }

    /** Inscription publique : le role est toujours USER. */
    @Transactional
    public UserResponse register(RegisterRequest r) {
        return create(r.name(), r.email(), r.password(), Role.USER, false);
    }

    /** Creation par un ADMIN (ou par le bootstrap) : le role est obligatoire. */
    @Transactional
    public UserResponse create(UserCreateRequest r) {
        return create(r.name(), r.email(), r.password(), r.role(), true);
    }

    private UserResponse create(String rawName, String rawEmail, String rawPassword, Role rawRole, boolean roleRequired) {
        FieldErrors e = new FieldErrors();
        String name = Validation.name(rawName, e);
        String email = Validation.email(rawEmail, e);
        String password = Validation.password(rawPassword, e);
        Role role = roleRequired ? Validation.role(rawRole, e) : rawRole;
        e.throwIfAny();

        if (users.existsByEmail(email)) {
            throw new ConflictException(EMAIL_TAKEN);
        }
        return flushSave(new User(name, email, encoder.encode(password), role));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest r) {
        User user = load(id);

        FieldErrors e = new FieldErrors();
        String name = Validation.name(r.getName(), e);
        String email = Validation.email(r.getEmail(), e);
        Role role = Validation.role(r.getRole(), e);
        String newHash = null;
        if (r.hasPassword()) {
            String password = Validation.password(r.getPassword(), e);   // null fourni => 400
            if (password != null) newHash = encoder.encode(password);
        }
        e.throwIfAny();

        // Un utilisateur peut conserver son email ; celui d'un autre compte => 409.
        users.findByEmail(email).ifPresent(other -> {
            if (!other.getId().equals(id)) throw new ConflictException(EMAIL_TAKEN);
        });

        user.setName(name);
        user.setEmail(email);
        user.setRole(role);
        if (newHash != null) user.setPasswordHash(newHash);   // sinon : hachage conserve
        return flushSave(user);
    }

    @Transactional
    public void delete(Long id) {
        if (!users.existsById(id)) throw new NotFoundException("Utilisateur introuvable");
        users.deleteById(id);
    }

    private User load(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }

    /** Flush immediat : une violation d'unicite (ecritures concurrentes) est traduite ici en 409. */
    private UserResponse flushSave(User user) {
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            if (DbErrors.isEmailUniqueViolation(ex)) {
                throw new ConflictException(EMAIL_TAKEN);
            }
            throw ex;   // toute autre erreur de base reste une erreur interne (500)
        }
    }
}
