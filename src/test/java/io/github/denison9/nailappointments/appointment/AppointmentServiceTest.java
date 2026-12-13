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
import io.github.denison9.nailappointments.shop.ShopRepository;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

// Integration tests: αληθινό service + αληθινή Postgres (nails_test).
// @Transactional: κάθε test κάνει rollback στο τέλος, η βάση μένει καθαρή.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AppointmentServiceTest {

    @Autowired
    AppointmentService appointmentService;
    @Autowired
    AppointmentRepository appointmentRepository;
    @Autowired
    ShopRepository shopRepository;
    @Autowired
    TechnicianRepository technicianRepository;
    @Autowired
    ClientRepository clientRepository;
    @Autowired
    SalonServiceRepository salonServiceRepository;

    Shop shop;
    Technician maria;
    Client eleni;
    SalonService gel;
    LocalDateTime start;
    LocalDateTime end;

    // Τρέχει πριν από ΚΑΘΕ test: κοινό Arrange. Η Μαρία του test δεν έχει ωράριο.
    @BeforeEach
    void setUp() {
        shop = shopRepository.save(new Shop("Μαγαζί μαμάς"));
        maria = technicianRepository.save(new Technician(shop, "Μαρία", "test-maria", "hash"));
        eleni = clientRepository.save(new Client(shop, "Ελένη", "6900000001"));
        gel = salonServiceRepository.save(new SalonService(shop, "Ημιμόνιμο", 40));
        start = LocalDateTime.now().plusDays(7).withHour(10).withMinute(0).withSecond(0).withNano(0);
        end = start.plusMinutes(40);
    }

    @Test
    void create_savesAppointment_whenAllRulesPass() {
        Appointment saved = appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);

        assertNotNull(saved.getId());
        assertEquals(AppointmentStatus.ACTIVE, saved.getStatus());
    }

    @Test
    void create_throwsOverlap_whenTechnicianIsBusy() {
        appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);

        assertThrows(AppointmentOverlapException.class,
                () -> appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true));
    }

    @Test
    void create_throwsWarning_whenNotConfirmed() {
        // Χωρίς ωράριο = εκτός ωραρίου = προειδοποίηση. Με false → άρνηση (422 στο HTTP).
        assertThrows(WarningNotConfirmedException.class,
                () -> appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), false));
    }

    @Test
    void create_throwsBusinessRule_whenMoreThanSixMonthsAhead() {
        LocalDateTime farStart = LocalDateTime.now().plusMonths(7);

        assertThrows(BusinessRuleException.class,
                () -> appointmentService.create(maria, eleni, farStart, farStart.plusMinutes(40),
                        maria, Set.of(gel), true));
    }

    @Test
    void create_throwsBusinessRule_whenEndIsNotAfterStart() {
        assertThrows(BusinessRuleException.class,
                () -> appointmentService.create(maria, eleni, start, start, maria, Set.of(gel), true));
    }

    @Test
    void create_throwsBusinessRule_whenNoServices() {
        assertThrows(BusinessRuleException.class,
                () -> appointmentService.create(maria, eleni, start, end, maria, Set.of(), true));
    }

    @Test
    void create_throwsNotFound_whenClientBelongsToOtherShop() {
        Shop otherShop = shopRepository.save(new Shop("Μαγαζί φίλης"));
        Client otherClient = clientRepository.save(new Client(otherShop, "Ξένη", "6900000002"));

        assertThrows(NotFoundException.class,
                () -> appointmentService.create(maria, otherClient, start, end, maria, Set.of(gel), true));
    }

    @Test
    void create_allowsSameTime_whenPreviousAppointmentCancelled() {
        Appointment first = appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);
        first.cancel(maria, LocalDateTime.now());
        appointmentRepository.saveAndFlush(first);

        Appointment second = appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);

        assertNotNull(second.getId());
    }

    // E1: ο κανόνας «όχι επικάλυψη» ισχύει και ΜΕΣΑ στη βάση (exclusion constraint, V2).
    // Παρακάμπτουμε επίτηδες το service: γράφουμε κατευθείαν με το repository.
    @Test
    void database_rejectsOverlappingActiveAppointments() {
        appointmentRepository.saveAndFlush(new Appointment(maria, eleni, start, end, maria, Set.of(gel),
                LocalDateTime.now()));
        Appointment overlapping = new Appointment(maria, eleni, start.plusMinutes(20), end.plusMinutes(20),
                maria, Set.of(gel), LocalDateTime.now());

        assertThrows(DataIntegrityViolationException.class,
                () -> appointmentRepository.saveAndFlush(overlapping));
    }

    // Ανενεργή υπηρεσία (π.χ. το μαγαζί σταμάτησε να την κάνει) δεν μπαίνει σε νέο ραντεβού.
    @Test
    void create_throwsBusinessRule_whenServiceInactive() {
        gel.setActive(false);

        assertThrows(BusinessRuleException.class,
                () -> appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true));
    }
}
