package io.github.denison9.nailappointments.technician;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/technicians")
public class TechnicianController {

    private final TechnicianService technicianService;

    public TechnicianController(TechnicianService technicianService) {
        this.technicianService = technicianService;
    }

    @GetMapping
    @Operation(summary = "Τεχνήτριες του μαγαζιού")
    public List<TechnicianResponse> show(@AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return technicianService.show(shopId).stream().map(TechnicianResponse::from).toList();
    }

}
