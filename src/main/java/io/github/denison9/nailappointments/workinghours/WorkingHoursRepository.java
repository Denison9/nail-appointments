package io.github.denison9.nailappointments.workinghours;


import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {
    List<WorkingHours> findByTechnicianIdAndDayOfWeek(Long technicianId, DayOfWeek dayOfWeek);
}
