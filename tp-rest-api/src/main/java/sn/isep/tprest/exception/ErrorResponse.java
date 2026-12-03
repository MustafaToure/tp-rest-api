package sn.isep.tprest.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Format commun des erreurs")
public record ErrorResponse(
        @Schema(example = "400") int status,
        @Schema(example = "Données invalides") String message,
        @Schema(description = "Erreurs par champ (si applicable)",
                example = "{\"price\":\"Le prix doit être strictement positif\"}")
        Map<String, String> errors,
        Instant timestamp,
        @Schema(example = "/api/products") String path) { }
