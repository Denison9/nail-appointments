package io.github.denison9.nailappointments.appointment;

import com.jayway.jsonpath.JsonPath;
import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
import io.github.denison9.nailappointments.security.TokenService;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.shop.ShopRepository;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.github.denison9.nailappointments.workinghours.WorkingHours;
import io.github.denison9.nailappointments.workinghours.WorkingHoursRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentRescheduleTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    TokenService tokenService;
    @Autowired
    AppointmentService appointmentService;
    @Autowired
    ShopRepository shopRepository;
    @Autowired
    TechnicianRepository technicianRepository;
    @Autowired
    ClientRepository clientRepository;
    @Autowired
    SalonServiceRepository salonServiceRepository;
    @Autowired
    WorkingHoursRepository workingHoursRepository;
    @Autowired
    JdbcTemplate jdbcTemplate;

    List<Long> shopIds = new ArrayList<>();
    Technician maria;
    Technician eleni;
    Technician sofia;
    Client client;
    Client otherClient;
    SalonService gel;
    SalonService design;
    LocalDate wednesday;
    Long oldId;

    @BeforeEach
    void setUp() {
        Shop shop = saveShop("Reschedule test shop");
        Shop otherShop = saveShop("Reschedule other shop");
        maria = saveTechnician(shop, "Μαρία", "reschedule-maria-");
        eleni = saveTechnician(shop, "Ελένη", "reschedule-eleni-");
        sofia = saveTechnician(otherShop, "Σοφία", "reschedule-sofia-");
        for (Technician technician : List.of(maria, eleni, sofia)) {
            workingHoursRepository.save(new WorkingHours(
                    technician, DayOfWeek.WEDNESDAY, LocalTime.of(9, 0), LocalTime.of(21, 0)));
        }
        client = clientRepository.save(new Client(shop, "Πελάτισσα", "6900000088"));
        otherClient = clientRepository.save(new Client(shop, "Άλλη πελάτισσα", "6900000089"));
        gel = salonServiceRepository.save(new SalonService(shop, "Ημιμόνιμο", 40));
        design = salonServiceRepository.save(new SalonService(shop, "Σχέδια", 30));
        wednesday = LocalDate.now().plusWeeks(1).with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY));
        oldId = saveAppointment(client, wednesday.atTime(15, 0), 90);
    }

    @AfterEach
    void cleanUp() {
        List<String> deletes = List.of(
                "delete from appointment_salon_service where appointment_id in (select id from appointment where shop_id = ?)",
                "delete from appointment where shop_id = ?",
                "delete from salon_service where shop_id = ?",
                "delete from client where shop_id = ?",
                "delete from working_hours where technician_id in (select id from technician where shop_id = ?)",
                "delete from technician where shop_id = ?",
                "delete from shop where id = ?");
        for (String sql : deletes) {
            for (Long shopId : shopIds) {
                jdbcTemplate.update(sql, shopId);
            }
        }
    }

    private Shop saveShop(String name) {
        Shop shop = shopRepository.save(new Shop(name));
        shopIds.add(shop.getId());
        return shop;
    }

    private Technician saveTechnician(Shop shop, String displayName, String usernamePrefix) {
        return technicianRepository.save(
                new Technician(shop, displayName, usernamePrefix + System.nanoTime(), "hash"));
    }

    private Long saveAppointment(Client forClient, LocalDateTime startAt, int durationMinutes) {
        return appointmentService.create(maria, forClient, startAt, startAt.plusMinutes(durationMinutes),
                maria, Set.of(gel, design), false).getId();
    }

    private String json(Technician technician, LocalDateTime startAt, boolean confirmWarnings) {
        return """
                {"technicianId": %d, "startAt": "%s", "durationMinutes": 90, "confirmWarnings": %b}
                """.formatted(technician.getId(), startAt, confirmWarnings);
    }

    private ResultActions reschedule(Technician currentTechnician, String json) throws Exception {
        return mockMvc.perform(post("/api/appointments/{id}/reschedule", oldId)
                .header("Authorization", "Bearer " + tokenService.createToken(currentTechnician))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private long newId(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String statusOf(Long id) {
        return jdbcTemplate.queryForObject("select status from appointment where id = ?", String.class, id);
    }

    private Long cancelledByOf(Long id) {
        return jdbcTemplate.queryForObject("select cancelled_by_id from appointment where id = ?", Long.class, id);
    }

    private Long createdByOf(Long id) {
        return jdbcTemplate.queryForObject("select created_by_id from appointment where id = ?", Long.class, id);
    }

    private int countAppointments() {
        int total = 0;
        for (Long shopId : shopIds) {
            total += jdbcTemplate.queryForObject(
                    "select count(*) from appointment where shop_id = ?", Integer.class, shopId);
        }
        return total;
    }

    private void assertRescheduled(long newId) {
        assertNotEquals(oldId, newId);
        assertEquals("CANCELLED", statusOf(oldId));
        assertEquals("ACTIVE", statusOf(newId));
        assertEquals(2, countAppointments());
    }

    private void assertOldStaysActive(int expectedAppointments) {
        assertEquals("ACTIVE", statusOf(oldId));
        assertEquals(expectedAppointments, countAppointments());
    }

    @Test
    void reschedule_returns201_cancelsOldAndKeepsClientAndServices() throws Exception {
        LocalDateTime start = wednesday.atTime(18, 0);

        ResultActions result = reschedule(eleni, json(maria, start, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.technicianId").value(maria.getId().intValue()))
                .andExpect(jsonPath("$.clientId").value(client.getId().intValue()))
                .andExpect(jsonPath("$.serviceIds",
                        containsInAnyOrder(gel.getId().intValue(), design.getId().intValue())))
                .andExpect(jsonPath("$.startAt", startsWith(wednesday + "T18:00")))
                .andExpect(jsonPath("$.endAt", startsWith(wednesday + "T19:30")));

        long newId = newId(result);
        assertRescheduled(newId);
        assertEquals(eleni.getId(), cancelledByOf(oldId));
        assertEquals(eleni.getId(), createdByOf(newId));
    }

    @Test
    void reschedule_returns201_whenNewTimeOverlapsOnlyWithOld() throws Exception {
        ResultActions result = reschedule(maria, json(maria, wednesday.atTime(15, 30), false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startAt", startsWith(wednesday + "T15:30")))
                .andExpect(jsonPath("$.endAt", startsWith(wednesday + "T17:00")));

        assertRescheduled(newId(result));
    }

    @Test
    void reschedule_returns201_whenTechnicianChanges() throws Exception {
        ResultActions result = reschedule(maria, json(eleni, wednesday.atTime(15, 0), false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.technicianId").value(eleni.getId().intValue()));

        assertRescheduled(newId(result));
    }

    @Test
    void reschedule_returns409_andKeepsOldActive_whenTimeTaken() throws Exception {
        Long otherId = saveAppointment(otherClient, wednesday.atTime(16, 30), 60);

        reschedule(maria, json(maria, wednesday.atTime(15, 30), false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertOldStaysActive(2);
        assertEquals("ACTIVE", statusOf(otherId));
    }

    @Test
    void reschedule_returns422_andKeepsOldActive_whenWarningNotConfirmed() throws Exception {
        reschedule(maria, json(maria, wednesday.plusDays(1).atTime(15, 0), false))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(422));

        assertOldStaysActive(1);
    }

    @Test
    void reschedule_returns201_whenWarningConfirmed() throws Exception {
        ResultActions result = reschedule(maria, json(maria, wednesday.plusDays(1).atTime(15, 0), true))
                .andExpect(status().isCreated());

        assertRescheduled(newId(result));
    }

    @Test
    void reschedule_returns409_whenAlreadyCancelled() throws Exception {
        appointmentService.cancel(oldId, maria.getShop().getId(), maria.getId());

        reschedule(eleni, json(maria, wednesday.atTime(18, 0), false))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        assertEquals("CANCELLED", statusOf(oldId));
        assertEquals(maria.getId(), cancelledByOf(oldId));
        assertEquals(1, countAppointments());
    }

    @Test
    void reschedule_returns404_whenAppointmentBelongsToOtherShop() throws Exception {
        reschedule(sofia, json(sofia, wednesday.atTime(18, 0), true))
                .andExpect(status().isNotFound());

        assertOldStaysActive(1);
    }

    @Test
    void reschedule_returns404_whenTechnicianBelongsToOtherShop() throws Exception {
        reschedule(maria, json(sofia, wednesday.atTime(18, 0), true))
                .andExpect(status().isNotFound());

        assertOldStaysActive(1);
    }

    @Test
    void reschedule_returns401_withoutToken() throws Exception {
        mockMvc.perform(post("/api/appointments/{id}/reschedule", oldId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(maria, wednesday.atTime(18, 0), false)))
                .andExpect(status().isUnauthorized());

        assertOldStaysActive(1);
    }
}
