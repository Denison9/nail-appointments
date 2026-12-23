package io.github.denison9.nailappointments.appointment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse create(@Valid @RequestBody CreateAppointmentRequest request,
                                      @AuthenticationPrincipal Jwt jwt) {

        Long createdById =jwt.getClaim("technicianId") ;
        Appointment saved = appointmentService.create(request, createdById);
        return AppointmentResponse.from(saved);
    }

    @GetMapping
    public List<AppointmentResponse> findForDay(@RequestParam LocalDate date,
                                                @RequestParam(required = false) Long technicianId,
                                                @AuthenticationPrincipal Jwt jwt){

        Long shopId = jwt.getClaim("shopId");
        return appointmentService.findForDay(shopId,date,technicianId).stream().map(AppointmentResponse::from).toList();

    }

    @GetMapping("/{id}")
    public AppointmentResponse findById(@PathVariable Long id,
                                        @AuthenticationPrincipal Jwt jwt) {
        Long shopId = jwt.getClaim("shopId");
        return AppointmentResponse.from(appointmentService.findById(id, shopId));
    }

    @PostMapping("/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable Long id,
                                      @AuthenticationPrincipal Jwt jwt){

        Long shopId =jwt.getClaim("shopId");
        Long technicianId = jwt.getClaim("technicianId");
        return AppointmentResponse.from(appointmentService.cancel(id,shopId,technicianId));
    }

    @PostMapping("/{id}/reschedule")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse reschedule(@PathVariable Long id,
                                          @Valid @RequestBody RescheduleAppointmentRequest request,
                                          @AuthenticationPrincipal Jwt jwt) {
        Long shopId = jwt.getClaim("shopId");
        Long technicianId = jwt.getClaim("technicianId");
        return AppointmentResponse.from(appointmentService.reschedule(id, shopId, technicianId, request));
    }

}
