package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;

@Schema(description = "Création d'un utilisateur par un ADMIN")
public record UserCreateRequest(
        @Schema(example = "Moussa Fall") String name,
        @Schema(example = "moussa.fall@example.test") String email,
        @Schema(example = "MotDePasse#Fictif2", format = "password") String password,
        Role role) { }
