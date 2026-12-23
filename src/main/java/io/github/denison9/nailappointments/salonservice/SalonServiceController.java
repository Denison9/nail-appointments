package io.github.denison9.nailappointments.salonservice;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/services")
public class SalonServiceController {

    private final SalonServiceService salonServiceService;

    public SalonServiceController(SalonServiceService salonServiceService) {
        this.salonServiceService = salonServiceService;
    }

    @GetMapping
    @Operation(summary = "Ενεργές υπηρεσίες του μαγαζιού")
    public List<SalonServiceResponse> find(@AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return salonServiceService.find(shopId).stream().map(SalonServiceResponse::from).toList();
    }

}
