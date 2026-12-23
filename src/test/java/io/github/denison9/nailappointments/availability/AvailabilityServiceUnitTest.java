package io.github.denison9.nailappointments.availability;

import io.github.denison9.nailappointments.appointment.Appointment;
import io.github.denison9.nailappointments.appointment.AppointmentService;
import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.github.denison9.nailappointments.workinghours.WorkingHours;
import io.github.denison9.nailappointments.workinghours.WorkingHoursRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceUnitTest {

    private static final ZoneId ATHENS = ZoneId.of("Europe/Athens");
    private static final LocalDate DAY = LocalDate.of(2027, 1, 6);

    @Mock
    TechnicianRepository technicianRepository;
    @Mock
    WorkingHoursRepository workingHoursRepository;
    @Mock
    AppointmentService appointmentService;

    Shop shop;
    Technician maria;

    @BeforeEach
    void setUp() {
        shop = new Shop("Μαγαζί μαμάς");
        maria = new Technician(shop, "Μαρία", "maria", "hash");
    }

    private Appointment appointment(LocalDateTime startAt, LocalDateTime endAt) {
        return new Appointment(maria, new Client(shop, "Ελένη", "6900000001"), startAt, endAt, maria,
                Set.of(new SalonService(shop, "Ημιμόνιμο", 40)), startAt.minusDays(1));
    }

    private List<AvailabilityWindow> findWindows(LocalDateTime now, LocalDate day, Appointment... appointments) {
        when(technicianRepository.findByIdAndShopId(7L, 1L)).thenReturn(Optional.of(maria));
        when(workingHoursRepository.findByTechnicianIdAndDayOfWeek(7L, day.getDayOfWeek()))
                .thenReturn(List.of(new WorkingHours(maria, day.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(17, 0))));
        when(appointmentService.findForDay(1L, day, 7L)).thenReturn(List.of(appointments));

        Clock clock = Clock.fixed(now.atZone(ATHENS).toInstant(), ATHENS);
        AvailabilityService availabilityService = new AvailabilityService(
                technicianRepository, workingHoursRepository, appointmentService, clock);
        return availabilityService.findWindows(1L, 7L, day, 40, null);
    }

    private AvailabilityWindow window(LocalDate day, LocalTime from, LocalTime to) {
        return new AvailabilityWindow(day.atTime(from), day.atTime(to));
    }

    @Test
    void findWindows_startsAtOpening_whenNowIsBeforeWorkingHours() {
        assertEquals(List.of(window(DAY, LocalTime.of(9, 0), LocalTime.of(16, 20))),
                findWindows(DAY.atTime(7, 30), DAY));
    }

    @Test
    void findWindows_startsAtNextFiveMinutes_whenNowIsInsideWorkingHours() {
        assertEquals(List.of(window(DAY, LocalTime.of(15, 5), LocalTime.of(16, 20))),
                findWindows(DAY.atTime(15, 3, 27), DAY));
    }

    @Test
    void findWindows_skipsToNextFiveMinutes_whenNowIsExactlyOnFive() {
        assertEquals(List.of(window(DAY, LocalTime.of(15, 10), LocalTime.of(16, 20))),
                findWindows(DAY.atTime(15, 5), DAY));
    }

    @Test
    void findWindows_returnsEmptyList_whenNowIsAfterWorkingHours() {
        assertEquals(List.of(), findWindows(DAY.atTime(18, 0), DAY));
    }

    @Test
    void findWindows_startsAtAppointmentEnd_whenNowIsInsideAppointment() {
        Appointment current = appointment(DAY.atTime(14, 50), DAY.atTime(15, 42));

        assertEquals(List.of(window(DAY, LocalTime.of(15, 42), LocalTime.of(16, 20))),
                findWindows(DAY.atTime(15, 3), DAY, current));
    }

    @Test
    void findWindows_returnsWholeDay_forTomorrow() {
        LocalDate tomorrow = DAY.plusDays(1);

        assertEquals(List.of(window(tomorrow, LocalTime.of(9, 0), LocalTime.of(16, 20))),
                findWindows(DAY.atTime(15, 3), tomorrow));
    }

    @Test
    void findWindows_returnsEmptyList_forYesterday() {
        LocalDate yesterday = DAY.minusDays(1);
        Appointment past = appointment(yesterday.atTime(10, 0), yesterday.atTime(10, 40));

        assertEquals(List.of(), findWindows(DAY.atTime(15, 3), yesterday, past));
    }
}
