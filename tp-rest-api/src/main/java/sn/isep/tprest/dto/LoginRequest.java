package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginRequest(
        @Schema(example = "awa.diop@example.test") String email,
        @Schema(example = "MotDePasse#Fictif1", format = "password") String password) { }
