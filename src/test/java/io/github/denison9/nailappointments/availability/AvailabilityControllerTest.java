package io.github.denison9.nailappointments.availability;

import io.github.denison9.nailappointments.appointment.Appointment;
import io.github.denison9.nailappointments.appointment.AppointmentRepository;
import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
import io.github.denison9.nailappointments.security.TokenService;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AvailabilityControllerTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    TokenService tokenService;
    @Autowired
    TechnicianRepository technicianRepository;
    @Autowired
    ClientRepository clientRepository;
    @Autowired
    SalonServiceRepository salonServiceRepository;
    @Autowired
    AppointmentRepository appointmentRepository;

    Technician maria;
    String token;
    String mariaId;

    @BeforeEach
    void setUp() {
        maria = technicianRepository.findByUsername("maria").orElseThrow();
        token = tokenService.createToken(maria);
        mariaId = maria.getId().toString();
    }

    private LocalDate nextDay(DayOfWeek day) {
        return LocalDate.now().plusWeeks(1).with(TemporalAdjusters.next(day));
    }

    private ResultActions getAvailability(LocalDate date, int durationMinutes, String technicianId) throws Exception {
        return mockMvc.perform(get("/api/availability")
                .header("Authorization", "Bearer " + token)
                .param("date", date.toString())
                .param("durationMinutes", String.valueOf(durationMinutes))
                .param("technicianId", technicianId));
    }

    private ResultActions getAvailabilityExcluding(LocalDate date, Long excludeAppointmentId) throws Exception {
        return mockMvc.perform(get("/api/availability")
                .header("Authorization", "Bearer " + token)
                .param("date", date.toString())
                .param("durationMinutes", "40")
                .param("technicianId", mariaId)
                .param("excludeAppointmentId", excludeAppointmentId.toString()));
    }

    private Appointment saveAppointment(Client client, SalonService service, LocalDateTime startAt, LocalDateTime endAt) {
        return saveAppointment(maria, client, service, startAt, endAt);
    }

    private Appointment saveAppointment(Technician technician, Client client, SalonService service,
                                        LocalDateTime startAt, LocalDateTime endAt) {
        return appointmentRepository.saveAndFlush(
                new Appointment(technician, client, startAt, endAt, technician, Set.of(service), LocalDateTime.now()));
    }

    private Appointment saveAppointmentFor(Technician technician, LocalDateTime startAt, LocalDateTime endAt) {
        Client client = clientRepository.save(new Client(technician.getShop(), "Test Client", "6900000099"));
        SalonService service = salonServiceRepository.save(new SalonService(technician.getShop(), "Test service", 40));
        return saveAppointment(technician, client, service, startAt, endAt);
    }

    private void expectGapsAroundTenOClock(ResultActions result, LocalDate day) throws Exception {
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].from").value(day + "T09:00:00"))
                .andExpect(jsonPath("$[0].to").value(day + "T09:20:00"))
                .andExpect(jsonPath("$[1].from").value(day + "T10:40:00"))
                .andExpect(jsonPath("$[1].to").value(day + "T16:20:00"));
    }

    @Test
    void findWindows_returnsGapsBetweenAppointments() throws Exception {
        LocalDate day = nextDay(DayOfWeek.WEDNESDAY);
        Client client = clientRepository.save(new Client(maria.getShop(), "Test Client", "6900000099"));
        SalonService service = salonServiceRepository.save(new SalonService(maria.getShop(), "Test service", 40));
        saveAppointment(client, service, day.atTime(10, 0), day.atTime(10, 40));
        saveAppointment(client, service, day.atTime(12, 0), day.atTime(13, 30));

        getAvailability(day, 40, mariaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].from").value(day + "T09:00:00"))
                .andExpect(jsonPath("$[0].to").value(day + "T09:20:00"))
                .andExpect(jsonPath("$[1].from").value(day + "T10:40:00"))
                .andExpect(jsonPath("$[1].to").value(day + "T11:20:00"))
                .andExpect(jsonPath("$[2].from").value(day + "T13:30:00"))
                .andExpect(jsonPath("$[2].to").value(day + "T16:20:00"));
    }

    @Test
    void findWindows_ignoresOnlyExcludedAppointment() throws Exception {
        LocalDate day = nextDay(DayOfWeek.WEDNESDAY);
        saveAppointmentFor(maria, day.atTime(10, 0), day.atTime(10, 40));
        Appointment excluded = saveAppointmentFor(maria, day.atTime(12, 0), day.atTime(13, 30));

        expectGapsAroundTenOClock(getAvailabilityExcluding(day, excluded.getId()), day);
    }

    @Test
    void findWindows_staysSame_whenExcludedAppointmentBelongsToOtherShop() throws Exception {
        LocalDate day = nextDay(DayOfWeek.WEDNESDAY);
        Technician sofia = technicianRepository.findByUsername("sofia").orElseThrow();
        saveAppointmentFor(maria, day.atTime(10, 0), day.atTime(10, 40));
        Appointment foreign = saveAppointmentFor(sofia, day.atTime(10, 0), day.atTime(10, 40));

        expectGapsAroundTenOClock(getAvailability(day, 40, mariaId), day);
        expectGapsAroundTenOClock(getAvailabilityExcluding(day, foreign.getId()), day);
    }

    @Test
    void findWindows_staysSame_whenExcludedAppointmentMissing() throws Exception {
        LocalDate day = nextDay(DayOfWeek.WEDNESDAY);
        saveAppointmentFor(maria, day.atTime(10, 0), day.atTime(10, 40));

        expectGapsAroundTenOClock(getAvailability(day, 40, mariaId), day);
        expectGapsAroundTenOClock(getAvailabilityExcluding(day, Long.MAX_VALUE), day);
    }

    @Test
    void findWindows_returnsEmptyList_onDayOff() throws Exception {
        getAvailability(nextDay(DayOfWeek.THURSDAY), 40, mariaId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void findWindows_returns400_whenDurationZero() throws Exception {
        getAvailability(nextDay(DayOfWeek.WEDNESDAY), 0, mariaId)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void findWindows_returns400_whenDateMissing() throws Exception {
        mockMvc.perform(get("/api/availability")
                        .header("Authorization", "Bearer " + token)
                        .param("durationMinutes", "40")
                        .param("technicianId", mariaId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findWindows_returns400_whenDurationMissing() throws Exception {
        mockMvc.perform(get("/api/availability")
                        .header("Authorization", "Bearer " + token)
                        .param("date", nextDay(DayOfWeek.WEDNESDAY).toString())
                        .param("technicianId", mariaId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findWindows_returns400_whenTechnicianMissing() throws Exception {
        mockMvc.perform(get("/api/availability")
                        .header("Authorization", "Bearer " + token)
                        .param("date", nextDay(DayOfWeek.WEDNESDAY).toString())
                        .param("durationMinutes", "40"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findWindows_returns401_withoutToken() throws Exception {
        mockMvc.perform(get("/api/availability")
                        .param("date", nextDay(DayOfWeek.WEDNESDAY).toString())
                        .param("durationMinutes", "40")
                        .param("technicianId", mariaId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void findWindows_returns404_forTechnicianOfOtherShop() throws Exception {
        String sofiaId = technicianRepository.findByUsername("sofia").orElseThrow().getId().toString();

        getAvailability(nextDay(DayOfWeek.WEDNESDAY), 40, sofiaId)
                .andExpect(status().isNotFound());
    }
}
