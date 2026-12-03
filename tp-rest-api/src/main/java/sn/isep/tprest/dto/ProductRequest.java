package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Création / modification d'un produit (name et price obligatoires)")
public record ProductRequest(
        @Schema(example = "Clavier") String name,
        @Schema(example = "Clavier mécanique AZERTY", nullable = true) String description,
        @Schema(description = "Strictement positif, au plus 2 décimales", example = "45.90") BigDecimal price) { }
