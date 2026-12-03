package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Inscription publique : le rôle est attribué par le serveur (USER). Fournir 'role' => 400.")
public record RegisterRequest(
        @Schema(example = "Awa Diop") String name,
        @Schema(example = "awa.diop@example.test") String email,
        @Schema(example = "MotDePasse#Fictif1", format = "password") String password) { }
