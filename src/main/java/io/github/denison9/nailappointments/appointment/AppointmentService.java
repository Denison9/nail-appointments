package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.exception.AppointmentOverlapException;
import io.github.denison9.nailappointments.exception.BusinessRuleException;
import io.github.denison9.nailappointments.exception.NotFoundException;
import io.github.denison9.nailappointments.exception.WarningNotConfirmedException;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.technician.Technician;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Set;

@Service
public class AppointmentService {

    private  final AppointmentRepository appointmentRepository;
    private final int maxReservationDate;

    public AppointmentService(AppointmentRepository appointmentRepository, @Value("${appointments.max-reservation}") int maxReservationDate){
        this.appointmentRepository = appointmentRepository;
        this.maxReservationDate = maxReservationDate;
    }


    public void checkTime (Long technicianId, LocalDateTime startAt, LocalDateTime endAt) {
        if (!endAt.isAfter(startAt)){
            throw new BusinessRuleException("Η ώρα τέλους πρέπει να είναι μετά την ώρα αρχής.");
        }

        if (appointmentRepository.existsOverlap(technicianId,startAt,endAt)){
            throw new AppointmentOverlapException("Η τεχνήτρια έχει ήδη ραντεβού αυτές τις ώρες. Διάλεξε άλλη ώρα ή άλλη τεχνήτρια.");
        }
    }

    public Appointment create(Technician technician, Client client, LocalDateTime startAt, LocalDateTime endAt,
                              Technician createdBy, Set<SalonService> services, boolean confirmWarnings){

        if (services.isEmpty()){
            throw new BusinessRuleException("Πρέπει να καταχωρηθεί έστω και μία υπηρεσία");
        }

        if (!client.getShop().getId().equals(createdBy.getShop().getId())){
            throw new NotFoundException("Δεν βρέθηκε");
        }

        if (!technician.getShop().getId().equals(createdBy.getShop().getId())){
            throw new NotFoundException("Δεν βρέθηκε");
        }

        for (SalonService s : services){
            if (!s.getShop().getId().equals(createdBy.getShop().getId())){
                throw new NotFoundException("Δεν βρέθηκε");
            }
        }

        if (startAt.isAfter(LocalDateTime.now().plusMonths(maxReservationDate))) {
            throw new BusinessRuleException("Δεν κλείνονται ραντεβού πάνω από "  + maxReservationDate + " μήνες μπροστά. Έλεγξε την ημερομηνία.");
        }


        checkTime(technician.getId(), startAt,endAt);

        if ( startAt.isBefore(LocalDateTime.now()) && !confirmWarnings){
            throw new WarningNotConfirmedException("Το ραντεβού είναι στο παρελθόν. Θέλεις σίγουρα να καταχωρηθεί;");
        }

        Appointment appointment = new Appointment(technician,client,startAt,endAt,createdBy,services);
        return appointmentRepository.save(appointment);
    }


}
