package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.exception.AppointmentOverlapException;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.shop.ShopRepository;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AppointmentServiceTest {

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

    @Test
    void create_savesAppointment_whenAllRulesPass() {
        // ARRANGE: δεδομένα στη βάση
        Shop shop = shopRepository.save(new Shop("Μαγαζί μαμάς"));
        Technician maria = technicianRepository.save(new Technician(shop, "Μαρία", "test-maria", "hash"));
        Client eleni = clientRepository.save(new Client(shop, "Ελένη", "6900000001"));
        SalonService gel = salonServiceRepository.save(new SalonService(shop, "Ημιμόνιμο", 40));
        LocalDateTime start = LocalDateTime.of(2027, 3, 15, 10, 0);
        LocalDateTime end = start.plusMinutes(40);
        Appointment saved = appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);
        assertNotNull(saved.getId());
        assertEquals(AppointmentStatus.ACTIVE, saved.getStatus());
    }

    @Test
    void create_throwsOverlap_whenTechnicianIsBusy() {
        // Arrange: δεδομένα και ένα ραντεβού που υπάρχει ήδη
        Shop shop = shopRepository.save(new Shop("Μαγαζί μαμάς"));
        Technician maria = technicianRepository.save(new Technician(shop, "Μαρία", "test-maria", "hash"));
        Client eleni = clientRepository.save(new Client(shop, "Ελένη", "6900000001"));
        SalonService gel = salonServiceRepository.save(new SalonService(shop, "Ημιμόνιμο", 40));
        LocalDateTime start = LocalDateTime.now().plusDays(7);
        LocalDateTime end = start.plusMinutes(40);
        appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true);

        // Act + Assert: δεύτερο ραντεβού την ίδια ώρα πρέπει να απορριφθεί
        assertThrows(AppointmentOverlapException.class,
                () -> appointmentService.create(maria, eleni, start, end, maria, Set.of(gel), true));
    }

}
