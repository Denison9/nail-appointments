package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.client.ClientRepository;
import io.github.denison9.nailappointments.exception.*;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.salonservice.SalonServiceRepository;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.github.denison9.nailappointments.workinghours.WorkingHours;
import io.github.denison9.nailappointments.workinghours.WorkingHoursRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AppointmentService {

    private static final String EXCLUSION_VIOLATION = "23P01";

    // 720 λεπτά = 12 ώρες: όριο ασφαλείας για λάθος πληκτρολόγησης, όχι κανόνας του μαγαζιού.
    // Ισχύει και για τη χειροκίνητη διάρκεια (@Max στο request) και για την αυτόματη από τις υπηρεσίες.
    public static final int MAX_DURATION_MINUTES = 720;

    private final AppointmentRepository appointmentRepository;
    private final int maxReservationDate;
    private final WorkingHoursRepository workingHoursRepository;
    private final TechnicianRepository technicianRepository;
    private final ClientRepository clientRepository;
    private final SalonServiceRepository salonServiceRepository;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository, @Value("${appointments.max-reservation}") int maxReservationDate, WorkingHoursRepository workingHoursRepository, TechnicianRepository technicianRepository, ClientRepository clientRepository, SalonServiceRepository salonServiceRepository, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.maxReservationDate = maxReservationDate;
        this.workingHoursRepository = workingHoursRepository;
        this.technicianRepository = technicianRepository;
        this.clientRepository = clientRepository;
        this.salonServiceRepository = salonServiceRepository;
        this.clock = clock;
    }

    public void checkTime(Long technicianId, LocalDateTime startAt, LocalDateTime endAt) {
        if (!endAt.isAfter(startAt)) {
            throw new BusinessRuleException("Η ώρα τέλους πρέπει να είναι μετά την ώρα αρχής.");
        }

        if (appointmentRepository.existsOverlap(technicianId, startAt, endAt)) {
            throw new AppointmentOverlapException("Η τεχνήτρια έχει ήδη ραντεβού αυτές τις ώρες. Διάλεξε άλλη ώρα ή άλλη τεχνήτρια.");
        }
    }


    @Transactional
    public Appointment create(CreateAppointmentRequest request, Long createdById) {
        Technician createdBy = technicianRepository.findById(createdById)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));
        Technician technician = technicianRepository.findById(request.technicianId())
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));

        Client client = clientRepository.findById(request.clientId())
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));

        Set<SalonService> services = new HashSet<>(salonServiceRepository.findAllById(request.serviceIds()));
        if (services.size() != request.serviceIds().size()) {
            throw new NotFoundException("Δεν βρέθηκε");
        }

        int duration;
        if (request.durationMinutes() == null) {
            duration = suggestDuration(services);
        } else {
            duration = request.durationMinutes();
        }
        // Τα ραντεβού μετράνε σε λεπτά: 10:00:37.123 γίνεται 10:00.
        LocalDateTime startAt = request.startAt().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime endAt = startAt.plusMinutes(duration);

        return create(technician, client, startAt, endAt,
                createdBy, services, Boolean.TRUE.equals(request.confirmWarnings()));
    }

    @Transactional
    public Appointment create(Technician technician, Client client, LocalDateTime startAt, LocalDateTime endAt,
                              Technician createdBy, Set<SalonService> services, boolean confirmWarnings) {

        if (services.isEmpty()) {
            throw new BusinessRuleException("Πρέπει να καταχωρηθεί έστω και μία υπηρεσία");
        }

        if (!client.getShop().getId().equals(createdBy.getShop().getId())) {
            throw new NotFoundException("Δεν βρέθηκε");
        }

        if (!technician.getShop().getId().equals(createdBy.getShop().getId())) {
            throw new NotFoundException("Δεν βρέθηκε");
        }

        for (SalonService s : services) {
            if (!s.getShop().getId().equals(createdBy.getShop().getId())) {
                throw new NotFoundException("Δεν βρέθηκε");
            }
            if (!s.isActive()) {
                throw new BusinessRuleException("Η υπηρεσία «" + s.getName() + "» δεν είναι πια διαθέσιμη.");
            }
        }

        if (Duration.between(startAt, endAt).toMinutes() > MAX_DURATION_MINUTES) {
            throw new BusinessRuleException("Το ραντεβού δεν μπορεί να ξεπερνά τις "
                    + MAX_DURATION_MINUTES / 60 + " ώρες. Έλεγξε τη διάρκεια ή τις υπηρεσίες.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (startAt.isAfter(now.plusMonths(maxReservationDate))) {
            throw new BusinessRuleException("Δεν κλείνονται ραντεβού πάνω από " + maxReservationDate + " μήνες μπροστά. Έλεγξε την ημερομηνία.");
        }


        checkTime(technician.getId(), startAt, endAt);
        List<String> warnings = new ArrayList<>();

        if (startAt.isBefore(now)) {
            warnings.add("Το ραντεβού είναι στο παρελθόν.");
        }

        if (!fitsWorkingHours(technician.getId(), startAt, endAt)) {
            warnings.add("Το ραντεβού είναι εκτός ωραρίου.");
        }

        if (!warnings.isEmpty() && !confirmWarnings) {
            throw new WarningNotConfirmedException(String.join(" ", warnings) + " Θέλεις σίγουρα να καταχωρηθεί;");
        }

        Appointment appointment = new Appointment(technician, client, startAt, endAt, createdBy, services, now);
        try {
            return appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            if (isOverlapViolation(e)) {
                throw new AppointmentOverlapException("Η ώρα μόλις κλείστηκε από άλλη τεχνήτρια. Διάλεξε άλλη ώρα.");
            }
            throw e;
        }
    }

    // Μόνο το exclusion constraint (V2) σημαίνει «διπλοκράτηση». Το PostgreSQL δίνει
    // SQLState 23P01 (exclusion_violation) μόνο σε αυτό. FK, NOT NULL κ.λπ. περνάνε ως έχουν.
    private boolean isOverlapViolation(DataIntegrityViolationException e) {
        Throwable cause = NestedExceptionUtils.getMostSpecificCause(e);
        return cause instanceof SQLException sql && EXCLUSION_VIOLATION.equals(sql.getSQLState());
    }

    private boolean fitsWorkingHours(Long technicianId, LocalDateTime startAt, LocalDateTime endAt) {
        if (!startAt.toLocalDate().equals(endAt.toLocalDate())) {
            return false;
        }
        DayOfWeek day = startAt.getDayOfWeek();
        LocalTime from = startAt.toLocalTime();
        LocalTime to = endAt.toLocalTime();
        List<WorkingHours> hours = new ArrayList<>(
                workingHoursRepository.findByTechnicianIdAndDayOfWeek(technicianId, day));
        hours.sort(Comparator.comparing(WorkingHours::getStartTime));

        // Προχωράμε από την ώρα έναρξης και «καλύπτουμε» χρόνο με τα διαστήματα στη σειρά.
        // Έτσι το 10-14 + 14-18 λειτουργεί σαν ένα 10-18 (το 13:30-14:30 χωράει),
        // ενώ το 10-14 + 17-21 αφήνει κενό (το 13:30-14:30 δεν χωράει).
        LocalTime coveredUntil = from;
        for (WorkingHours h : hours) {
            if (h.getStartTime().isAfter(coveredUntil)) {
                break; // κενό στο ωράριο πριν φτάσουμε στο τέλος του ραντεβού
            }
            if (h.getEndTime().isAfter(coveredUntil)) {
                coveredUntil = h.getEndTime();
            }
            if (!coveredUntil.isBefore(to)) {
                return true;
            }
        }
        return false;
    }

    public int suggestDuration(Set<SalonService> services) {
        int total = 0;
        for (SalonService s : services) {
            total += s.getDefaultDurationMinutes();
        }
        return total;
    }

    public List<Appointment> findForDay(Long shopId, LocalDate day, Long technicianId) {
        LocalDateTime from = day.atStartOfDay();
        LocalDateTime to = day.plusDays(1).atStartOfDay();

        if (technicianId == null) {
            return appointmentRepository.findByShopIdAndStatusAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(shopId, AppointmentStatus.ACTIVE, from, to);
        }
        return appointmentRepository.findByShopIdAndTechnicianIdAndStatusAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(shopId, technicianId, AppointmentStatus.ACTIVE, from, to);
    }

    public Appointment findById(Long id, Long shopId) {
        return appointmentRepository.findByIdAndShopId(id, shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));
    }

    @Transactional
    public Appointment cancel(Long id, Long shopId, Long technicianId) {
        Appointment appointment = findById(id, shopId);
        Technician technician = technicianRepository.findByIdAndShopId(technicianId, shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));
        appointment.cancel(technician, LocalDateTime.now(clock));
        // flush εδώ: αν υπάρχει σύγκρουση έκδοσης, να φανεί μέσα στη μέθοδο
        // (ObjectOptimisticLockingFailureException) και όχι στο commit.
        return appointmentRepository.saveAndFlush(appointment);
    }

}
