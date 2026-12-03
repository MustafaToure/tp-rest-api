package sn.isep.tprest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.dto.LoginRequest;
import sn.isep.tprest.dto.LoginResponse;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.exception.ErrorResponse;
import sn.isep.tprest.service.AuthService;
import sn.isep.tprest.service.UserService;

import java.net.URI;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentification", description = "Routes publiques (aucun token requis)")
@ApiResponse(responseCode = "400", description = "Données invalides ou corps illisible",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
public class AuthController {

    private final UserService userService;
    private final AuthService authService;

    public AuthController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @SecurityRequirements   // route explicitement publique
    @Operation(summary = "Inscrire un compte USER (public)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Compte créé (rôle USER)"),
            @ApiResponse(responseCode = "409", description = "Email déjà utilisé",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public ResponseEntity<UserResponse> register(@RequestBody RegisterRequest request) {
        UserResponse created = userService.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/users/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/login")
    @SecurityRequirements   // route explicitement publique
    @Operation(summary = "Authentifier et obtenir un JWT (public)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authentification réussie"),
            @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))})
    public LoginResponse login(@RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
