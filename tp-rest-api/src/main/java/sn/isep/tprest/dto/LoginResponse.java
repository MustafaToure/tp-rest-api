package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "JWT signé HS256") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(description = "Durée de validité en secondes", example = "900") long expiresIn) { }
