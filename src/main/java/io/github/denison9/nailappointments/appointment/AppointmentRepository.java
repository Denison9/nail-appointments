package io.github.denison9.nailappointments.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {


    @Query("""
        select count(a) > 0
        from Appointment a
        where a.technician.id = :technicianId
          and a.status = io.github.denison9.nailappointments.appointment.AppointmentStatus.ACTIVE
          and :newStart < a.endAt
          and a.startAt < :newEnd
        """)
    boolean existsOverlap(@Param("technicianId") Long technicianId,
                          @Param("newStart")LocalDateTime newStart,
                          @Param("newEnd") LocalDateTime newEnd);



    List<Appointment> findByShopIdAndStatusAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
            Long shopId, AppointmentStatus status, LocalDateTime from, LocalDateTime to);

    List<Appointment> findByShopIdAndTechnicianIdAndStatusAndStartAtGreaterThanEqualAndStartAtLessThanOrderByStartAtAsc(
            Long shopId, Long technicianId, AppointmentStatus status, LocalDateTime from, LocalDateTime to);

    Optional<Appointment> findByIdAndShopId(Long id, Long shopId);

}
