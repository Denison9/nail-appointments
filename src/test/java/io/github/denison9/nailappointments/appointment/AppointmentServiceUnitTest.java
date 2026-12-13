package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.exception.AppointmentOverlapException;
import io.github.denison9.nailappointments.exception.BusinessRuleException;
import io.github.denison9.nailappointments.exception.NotFoundException;
import io.github.denison9.nailappointments.exception.WarningNotConfirmedException;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Unit tests: ΧΩΡΙΣ Spring και ΧΩΡΙΣ βάση. Τα repositories είναι ψεύτικα (mocks),
// και εμείς τους λέμε τι να απαντήσουν. Δοκιμάζουμε μόνο τη λογική της νέας create(request, ...).
@ExtendWith(MockitoExtension.class)
class AppointmentServiceUnitTest {

    @Mock
    AppointmentRepository appointmentRepository;
    @Mock
    WorkingHoursRepository workingHoursRepository;
    @Mock
    TechnicianRepository technicianRepository;
    @Mock
    ClientRepository clientRepository;
    @Mock
    SalonServiceRepository salonServiceRepository;

    AppointmentService appointmentService;

    Technician maria;
    Client eleni;
    SalonService gel;
    LocalDateTime start;

    @BeforeEach
    void setUp() {
        // Φτιάχνουμε το service με το χέρι: 6 = μήνες μπροστά (όπως στο application.properties).
        appointmentService = new AppointmentService(appointmentRepository, 6, workingHoursRepository,
                technicianRepository, clientRepository, salonServiceRepository,
                Clock.system(ZoneId.of("Europe/Athens")));

        // Χωρίς βάση δεν μπαίνουν id μόνα τους, οπότε τα βάζουμε εμείς.
        Shop shop = new Shop("Μαγαζί μαμάς");
        ReflectionTestUtils.setField(shop, "id", 1L);
        maria = new Technician(shop, "Μαρία", "maria", "hash");
        ReflectionTestUtils.setField(maria, "id", 7L);
        eleni = new Client(shop, "Ελένη", "6900000001");
        ReflectionTestUtils.setField(eleni, "id", 11L);
        gel = new SalonService(shop, "Ημιμόνιμο", 40);
        ReflectionTestUtils.setField(gel, "id", 7L);

        start = LocalDateTime.now().plusDays(7).withHour(10).withMinute(0).withSecond(0).withNano(0);
    }

    // Βοηθητική: «η βάση βρίσκει τη Μαρία, την Ελένη και το ημιμόνιμο».
    private void databaseFindsEverything() {
        when(technicianRepository.findById(7L)).thenReturn(Optional.of(maria));
        when(clientRepository.findById(11L)).thenReturn(Optional.of(eleni));
        when(salonServiceRepository.findAllById(Set.of(7L))).thenReturn(List.of(gel));
    }

    // Βοηθητική: «η αποθήκευση πετυχαίνει και επιστρέφει ό,τι της δώσαμε».
    private void saveSucceeds() {
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void create_throwsNotFound_whenLoggedInTechnicianMissing() {
        when(technicianRepository.findById(7L)).thenReturn(Optional.empty());
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), null, true);

        assertThrows(NotFoundException.class, () -> appointmentService.create(request, 7L));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_throwsNotFound_whenClientMissing() {
        when(technicianRepository.findById(7L)).thenReturn(Optional.of(maria));
        when(clientRepository.findById(999L)).thenReturn(Optional.empty());
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 999L, start, Set.of(7L), null, true);

        assertThrows(NotFoundException.class, () -> appointmentService.create(request, 7L));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_throwsNotFound_whenOneServiceMissing() {
        when(technicianRepository.findById(7L)).thenReturn(Optional.of(maria));
        when(clientRepository.findById(11L)).thenReturn(Optional.of(eleni));
        // Ζητάμε 7 και 99, η βάση βρίσκει μόνο το 7.
        when(salonServiceRepository.findAllById(Set.of(7L, 99L))).thenReturn(List.of(gel));
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L, 99L), null, true);

        assertThrows(NotFoundException.class, () -> appointmentService.create(request, 7L));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_usesServiceDuration_whenDurationIsNull() {
        databaseFindsEverything();
        saveSucceeds();
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), null, true);

        Appointment saved = appointmentService.create(request, 7L);

        assertEquals(start.plusMinutes(40), saved.getEndAt());
    }

    @Test
    void create_rejectsAutomaticDuration_overMaximum() {
        // Δύο υπηρεσίες των 400 λεπτών = 800 > 720. Το @Max του request δεν το πιάνει,
        // γιατί η διάρκεια δεν δόθηκε με το χέρι: πρέπει να το πιάσει το service.
        SalonService longOne = new SalonService(gel.getShop(), "Μακρύ 1", 400);
        ReflectionTestUtils.setField(longOne, "id", 21L);
        SalonService longTwo = new SalonService(gel.getShop(), "Μακρύ 2", 400);
        ReflectionTestUtils.setField(longTwo, "id", 22L);
        when(technicianRepository.findById(7L)).thenReturn(Optional.of(maria));
        when(clientRepository.findById(11L)).thenReturn(Optional.of(eleni));
        when(salonServiceRepository.findAllById(Set.of(21L, 22L))).thenReturn(List.of(longOne, longTwo));
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(21L, 22L), null, true);

        assertThrows(BusinessRuleException.class, () -> appointmentService.create(request, 7L));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_acceptsDuration_exactlyAtMaximum() {
        databaseFindsEverything();
        saveSucceeds();
        CreateAppointmentRequest request = new CreateAppointmentRequest(
                7L, 11L, start, Set.of(7L), AppointmentService.MAX_DURATION_MINUTES, true);

        Appointment saved = appointmentService.create(request, 7L);

        assertEquals(start.plusMinutes(AppointmentService.MAX_DURATION_MINUTES), saved.getEndAt());
    }

    @Test
    void create_usesManualDuration_whenGiven() {
        databaseFindsEverything();
        saveSucceeds();
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), 60, true);

        Appointment saved = appointmentService.create(request, 7L);

        assertEquals(start.plusMinutes(60), saved.getEndAt());
    }

    @Test
    void create_treatsNullConfirmWarningsAsNo() {
        databaseFindsEverything();
        // Το mock ωραρίου επιστρέφει άδεια λίστα = εκτός ωραρίου = προειδοποίηση.
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), null, null);

        assertThrows(WarningNotConfirmedException.class, () -> appointmentService.create(request, 7L));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    // E1 από την πλευρά του service: αν η βάση αρνηθεί (constraint), βγαίνει AppointmentOverlapException.
    @Test
    void create_throwsOverlap_whenDatabaseConstraintFails() {
        databaseFindsEverything();
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenThrow(new DataIntegrityViolationException("no_overlapping_active_appointments",
                        new SQLException("conflicting key value violates exclusion constraint", "23P01")));
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), null, true);

        assertThrows(AppointmentOverlapException.class, () -> appointmentService.create(request, 7L));
    }

    // Άλλη παραβίαση (εδώ foreign key, 23503) ΔΕΝ πρέπει να εμφανίζεται ως «η ώρα κλείστηκε».
    @Test
    void create_rethrowsOriginal_whenOtherConstraintFails() {
        databaseFindsEverything();
        when(appointmentRepository.saveAndFlush(any(Appointment.class)))
                .thenThrow(new DataIntegrityViolationException("fk violation",
                        new SQLException("violates foreign key constraint", "23503")));
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start, Set.of(7L), null, true);

        assertThrows(DataIntegrityViolationException.class, () -> appointmentService.create(request, 7L));
    }

    // Ωράριο σε δύο συνεχόμενα κομμάτια (10-14 και 14-18): το 13:30-14:30 είναι ΜΕΣΑ στο ωράριο.
    @Test
    void create_noWarning_whenAppointmentSpansAdjacentWorkingHours() {
        databaseFindsEverything();
        saveSucceeds();
        LocalDateTime at1330 = start.withHour(13).withMinute(30);
        when(workingHoursRepository.findByTechnicianIdAndDayOfWeek(7L, at1330.getDayOfWeek()))
                .thenReturn(List.of(
                        new WorkingHours(maria, at1330.getDayOfWeek(), LocalTime.of(14, 0), LocalTime.of(18, 0)),
                        new WorkingHours(maria, at1330.getDayOfWeek(), LocalTime.of(10, 0), LocalTime.of(14, 0))));
        // confirmWarnings = false: αν έβγαινε προειδοποίηση, θα είχαμε WarningNotConfirmedException.
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, at1330, Set.of(7L), 60, false);

        Appointment saved = appointmentService.create(request, 7L);

        assertEquals(at1330.plusMinutes(60), saved.getEndAt());
    }

    // Ωράριο με κενό (10-14 και 17-21): το 13:30-14:30 βγαίνει έξω, άρα προειδοποίηση.
    @Test
    void create_warns_whenAppointmentFallsIntoWorkingHoursGap() {
        databaseFindsEverything();
        LocalDateTime at1330 = start.withHour(13).withMinute(30);
        when(workingHoursRepository.findByTechnicianIdAndDayOfWeek(7L, at1330.getDayOfWeek()))
                .thenReturn(List.of(
                        new WorkingHours(maria, at1330.getDayOfWeek(), LocalTime.of(10, 0), LocalTime.of(14, 0)),
                        new WorkingHours(maria, at1330.getDayOfWeek(), LocalTime.of(17, 0), LocalTime.of(21, 0))));
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, at1330, Set.of(7L), 60, false);

        assertThrows(WarningNotConfirmedException.class, () -> appointmentService.create(request, 7L));
    }

    @Test
    void create_truncatesStartToMinutes() {
        databaseFindsEverything();
        saveSucceeds();
        CreateAppointmentRequest request =
                new CreateAppointmentRequest(7L, 11L, start.plusSeconds(37).plusNanos(123_000_000),
                        Set.of(7L), null, true);

        Appointment saved = appointmentService.create(request, 7L);

        assertEquals(start, saved.getStartAt());
    }
}
