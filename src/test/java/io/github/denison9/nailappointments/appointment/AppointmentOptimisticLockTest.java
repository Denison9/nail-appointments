package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.shop.ShopRepository;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

// R12 με ταυτόχρονες ακυρώσεις. ΧΩΡΙΣ @Transactional στην κλάση: θέλουμε κάθε βήμα
// να γίνει commit, όπως δύο ξεχωριστά HTTP requests. Γι' αυτό καθαρίζουμε με το χέρι στο @AfterEach.
@SpringBootTest
@ActiveProfiles("test")
class AppointmentOptimisticLockTest {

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
    Technician eleni;
    Client client;
    SalonService gel;
    Long appointmentId;

    @BeforeEach
    void setUp() {
        shop = shopRepository.save(new Shop("Lock test shop"));
        maria = technicianRepository.save(new Technician(shop, "Μαρία", "lock-maria-" + System.nanoTime(), "hash"));
        eleni = technicianRepository.save(new Technician(shop, "Ελένη", "lock-eleni-" + System.nanoTime(), "hash"));
        client = clientRepository.save(new Client(shop, "Πελάτισσα", "6900000077"));
        gel = salonServiceRepository.save(new SalonService(shop, "Ημιμόνιμο", 40));
        LocalDateTime start = LocalDateTime.now().plusDays(10).withHour(10).truncatedTo(ChronoUnit.HOURS);
        appointmentId = appointmentService
                .create(maria, client, start, start.plusMinutes(40), maria, Set.of(gel), true)
                .getId();
    }

    @AfterEach
    void cleanUp() {
        appointmentRepository.deleteById(appointmentId);
        salonServiceRepository.delete(gel);
        clientRepository.delete(client);
        technicianRepository.delete(maria);
        technicianRepository.delete(eleni);
        shopRepository.delete(shop);
    }

    @Test
    void secondCancel_withStaleVersion_isRejected() {
        // 1. Η Ελένη ανοίγει το ραντεβού: το βλέπει ACTIVE (έκδοση 0).
        Appointment elenisCopy = appointmentRepository.findById(appointmentId).orElseThrow();

        // 2. Στο μεταξύ η Μαρία το ακυρώνει και γίνεται commit (έκδοση 1).
        appointmentService.cancel(appointmentId, shop.getId(), maria.getId());

        // 3. Η Ελένη ακυρώνει το δικό της, παλιό αντίγραφο και προσπαθεί να το αποθηκεύσει.
        elenisCopy.cancel(eleni, LocalDateTime.now());

        assertThrows(OptimisticLockingFailureException.class,
                () -> appointmentRepository.save(elenisCopy));

        // Η ακύρωση της Μαρίας έμεινε ανέγγιχτη (R11/R12).
        Appointment saved = appointmentRepository.findById(appointmentId).orElseThrow();
        assertEquals(AppointmentStatus.CANCELLED, saved.getStatus());
        assertEquals(maria.getId(), saved.getCancelledBy().getId());
        assertEquals(1L, saved.getVersion());
    }
}
