package io.github.denison9.nailappointments.security;

import io.github.denison9.nailappointments.config.ApiErrors;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final TechnicianRepository technicianRepository;
    private final TokenService tokenService;

    public AuthController(AuthenticationManager authenticationManager,TechnicianRepository technicianRepository, TokenService tokenService){
        this.authenticationManager = authenticationManager;
        this.technicianRepository = technicianRepository;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    @Operation(summary = "Σύνδεση, επιστρέφει token")
    @ApiErrors(400)
    @SecurityRequirements
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        Technician technician = technicianRepository.findByUsername(request.username())
                .orElseThrow();

        String token = tokenService.createToken(technician);
        return new LoginResponse(token);
    }

    @GetMapping("/me")
    @Operation(summary = "Η συνδεδεμένη τεχνήτρια")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new MeResponse(
                jwt.getSubject(),
                jwt.getClaim("technicianId"),
                jwt.getClaim("shopId")
    );
    }
}