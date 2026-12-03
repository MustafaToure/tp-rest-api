package sn.isep.tprest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import sn.isep.tprest.entity.Product;

import java.math.BigDecimal;

public record ProductResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Clavier") String name,
        @Schema(example = "Clavier mécanique AZERTY") String description,
        @Schema(example = "45.90") BigDecimal price) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getPrice());
    }
}
