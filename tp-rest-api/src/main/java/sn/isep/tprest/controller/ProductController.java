package sn.isep.tprest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.config.OpenApiConfig;
import sn.isep.tprest.dto.ProductRequest;
import sn.isep.tprest.dto.ProductResponse;
import sn.isep.tprest.exception.ErrorResponse;
import sn.isep.tprest.service.ProductService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Produits", description = "Lecture : USER ou ADMIN. Écriture : ADMIN uniquement.")
@SecurityRequirement(name = OpenApiConfig.BEARER)
@ApiResponses({
        @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
        @ApiResponse(responseCode = "403", description = "Rôle insuffisant",
                content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Lister les produits (USER ou ADMIN)")
    @ApiResponse(responseCode = "200", description = "Liste (éventuellement vide)")
    public List<ProductResponse> list() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un produit (USER ou ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produit trouvé"),
            @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit inexistant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public ProductResponse get(@PathVariable Long id) {
        return service.findById(id);
    }

    @PostMapping
    @Operation(summary = "Créer un produit (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Produit créé (en-tête Location)"),
            @ApiResponse(responseCode = "400", description = "Données invalides",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public ResponseEntity<ProductResponse> create(@RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un produit (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Produit modifié"),
            @ApiResponse(responseCode = "400", description = "Données ou identifiant invalides",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit inexistant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public ProductResponse update(@PathVariable Long id, @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un produit (ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Produit supprimé"),
            @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Produit inexistant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
