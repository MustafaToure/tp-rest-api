package sn.isep.tprest.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;

/**
 * Modification d'un utilisateur. On distingue "password absent" (conserver le hachage)
 * de "password: null" (invalide => 400) grace au drapeau positionne par le setter.
 */
@Schema(description = "Modification d'un utilisateur. 'password' est facultatif : absent = hachage conservé.")
public class UserUpdateRequest {

    @Schema(example = "Moussa Fall")
    private String name;
    @Schema(example = "moussa.fall@example.test")
    private String email;
    private Role role;
    @Schema(example = "NouveauMotDePasse#3", format = "password")
    private String password;
    private boolean passwordProvided;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public String getPassword() { return password; }

    @JsonSetter("password")
    public void setPassword(String password) {
        this.password = password;
        this.passwordProvided = true;   // appele aussi pour "password": null
    }

    /** Ce n'est pas un accesseur JavaBean : Jackson et Springdoc l'ignorent. */
    public boolean hasPassword() { return passwordProvided; }
}
