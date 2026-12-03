package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

public record UserResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Awa Diop") String name,
        @Schema(example = "awa.diop@example.test") String email,
        Role role) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole());
    }
}
