package sn.isep.tprest.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import sn.isep.tprest.dto.UserCreateRequest;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.exception.ConflictException;
import sn.isep.tprest.exception.InvalidDataException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.service.UserService;

/**
 * Initialisation du premier ADMIN. Active uniquement avec le profil "bootstrap" (en plus de "tp").
 * Meme validation et meme hachage que toute autre creation (passe par UserService).
 */
@Component
@Profile("bootstrap")
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserService userService;
    private final UserRepository users;
    private final String name;
    private final String email;
    private final String password;

    public BootstrapAdminRunner(UserService userService, UserRepository users,
                                @Value("${BOOTSTRAP_ADMIN_NAME:}") String name,
                                @Value("${BOOTSTRAP_ADMIN_EMAIL:}") String email,
                                @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        this.userService = userService;
        this.users = users;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.ADMIN)) {
            log.info("Bootstrap : un ADMIN existe déjà, aucun compte n'a été modifié. Retirez le profil bootstrap.");
            return;
        }
        try {
            userService.create(new UserCreateRequest(name, email, password, Role.ADMIN));
            log.info("Bootstrap : premier ADMIN créé. Arrêtez l'application, retirez le profil bootstrap "
                    + "et les variables BOOTSTRAP_ADMIN_*, puis redémarrez avec le profil tp seul.");
        } catch (InvalidDataException ex) {
            throw new IllegalStateException("Bootstrap impossible : variables BOOTSTRAP_ADMIN_* invalides "
                    + ex.getErrors(), ex);
        } catch (ConflictException ex) {
            throw new IllegalStateException("Bootstrap interrompu : l'email choisi est déjà utilisé par un compte "
                    + "existant (il n'a été ni promu ni modifié). Choisissez un autre email.", ex);
        }
    }
}
