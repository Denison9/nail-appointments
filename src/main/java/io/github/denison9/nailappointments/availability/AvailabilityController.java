package io.github.denison9.nailappointments.availability;

import io.github.denison9.nailappointments.config.ApiErrors;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/availability")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping
    @Operation(summary = "Διαθέσιμα διαστήματα έναρξης για μια διάρκεια")
    @ApiErrors({400, 404})
    public List<AvailabilityWindow> findWindows(@RequestParam LocalDate date,
                                                @RequestParam int durationMinutes,
                                                @RequestParam Long technicianId,
                                                @RequestParam(required = false) Long excludeAppointmentId,
                                                @AuthenticationPrincipal Jwt jwt) {
        Long shopId = jwt.getClaim("shopId");
        return availabilityService.findWindows(shopId, technicianId, date, durationMinutes, excludeAppointmentId);
    }

}
