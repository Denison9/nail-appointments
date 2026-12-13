package io.github.denison9.nailappointments.appointment;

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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Web tests για POST /api/appointments: όλοι οι κωδικοί που ελέγξαμε με PowerShell στο 4c.
// Χρησιμοποιεί τη seed Μαρία (ωράριο Τρίτη 10-14 / 17-21, Τετάρτη 9-17, Πέμπτη κανένα).
// @Transactional: ό,τι γράφεται (πελάτισσα, υπηρεσία, ραντεβού) σβήνεται στο τέλος.
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AppointmentControllerTest {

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

    String token;
    Long mariaId;
    Long clientId;
    Long serviceId;

    @BeforeEach
    void setUp() {
        Technician maria = technicianRepository.findByUsername("maria").orElseThrow();
        token = tokenService.createToken(maria);
        mariaId = maria.getId();
        clientId = clientRepository.save(new Client(maria.getShop(), "Test Client", "6900000099")).getId();
        serviceId = salonServiceRepository.save(new SalonService(maria.getShop(), "Test service", 40)).getId();
    }

    // Η μέρα αυτή, 1 με 2 εβδομάδες από σήμερα (πάντα μέλλον, πάντα κάτω από 6 μήνες).
    private LocalDateTime nextDayAt(DayOfWeek day, int hour) {
        return LocalDate.now().plusWeeks(1).with(TemporalAdjusters.next(day)).atTime(hour, 0);
    }

    private String json(Long clientId, LocalDateTime startAt) {
        return """
                {"technicianId": %d, "clientId": %d, "startAt": "%s", "serviceIds": [%d]}
                """.formatted(mariaId, clientId, startAt, serviceId);
    }

    private ResultActions postAppointment(String json) throws Exception {
        return mockMvc.perform(post("/api/appointments")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void create_returns201_whenValid() throws Exception {
        LocalDateTime start = nextDayAt(DayOfWeek.WEDNESDAY, 10);

        postAppointment(json(clientId, start))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.technicianId").value(mariaId.intValue()))
                .andExpect(jsonPath("$.endAt", startsWith(start.toLocalDate() + "T10:40")))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void create_returns401_withoutToken() throws Exception {
        mockMvc.perform(post("/api/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(clientId, nextDayAt(DayOfWeek.WEDNESDAY, 10))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns400_whenStartAtMissing() throws Exception {
        postAppointment("""
                {"technicianId": %d, "clientId": %d, "serviceIds": [%d]}
                """.formatted(mariaId, clientId, serviceId))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_returns400_whenMoreThanSixMonthsAhead() throws Exception {
        LocalDateTime farStart = LocalDate.now().plusMonths(7).atTime(10, 0);

        postAppointment(json(clientId, farStart))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void create_returns404_whenClientMissing() throws Exception {
        postAppointment(json(999999L, nextDayAt(DayOfWeek.WEDNESDAY, 10)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void create_returns409_whenTimeTaken() throws Exception {
        LocalDateTime start = nextDayAt(DayOfWeek.WEDNESDAY, 10);
        postAppointment(json(clientId, start)).andExpect(status().isCreated());

        postAppointment(json(clientId, start))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void create_returns422_whenOutsideWorkingHoursAndNotConfirmed() throws Exception {
        postAppointment(json(clientId, nextDayAt(DayOfWeek.THURSDAY, 10)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void create_returns201_whenOutsideWorkingHoursButConfirmed() throws Exception {
        postAppointment("""
                {"technicianId": %d, "clientId": %d, "startAt": "%s", "serviceIds": [%d],
                 "confirmWarnings": true}
                """.formatted(mariaId, clientId, nextDayAt(DayOfWeek.THURSDAY, 10), serviceId))
                .andExpect(status().isCreated());
    }

    @Test
    void create_returns400_whenDurationTooLong() throws Exception {
        postAppointment("""
                {"technicianId": %d, "clientId": %d, "startAt": "%s", "serviceIds": [%d],
                 "durationMinutes": 50000}
                """.formatted(mariaId, clientId, nextDayAt(DayOfWeek.WEDNESDAY, 10), serviceId))
                .andExpect(status().isBadRequest());
    }
}
