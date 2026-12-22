package io.github.denison9.nailappointments.availability;

import io.github.denison9.nailappointments.appointment.Appointment;
import io.github.denison9.nailappointments.appointment.AppointmentService;
import io.github.denison9.nailappointments.exception.BusinessRuleException;
import io.github.denison9.nailappointments.exception.NotFoundException;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.github.denison9.nailappointments.workinghours.WorkingHours;
import io.github.denison9.nailappointments.workinghours.WorkingHoursRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AvailabilityService {

    private final TechnicianRepository technicianRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final AppointmentService appointmentService;

    public AvailabilityService(TechnicianRepository technicianRepository, WorkingHoursRepository workingHoursRepository, AppointmentService appointmentService) {
        this.technicianRepository = technicianRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.appointmentService = appointmentService;
    }

    public List<AvailabilityWindow> findWindows(Long shopId, Long technicianId, LocalDate day, int durationMinutes) {
        if (durationMinutes <= 0) {
            throw new BusinessRuleException("Η διάρκεια πρέπει να είναι μεγαλύτερη από 0 λεπτά.");
        }
        technicianRepository.findByIdAndShopId(technicianId, shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε."));
        List<WorkingHours> workingHours = new ArrayList<>(
                workingHoursRepository.findByTechnicianIdAndDayOfWeek(technicianId, day.getDayOfWeek()));
        List<Appointment> appointments = appointmentService.findForDay(shopId, day, technicianId);

        List<AvailabilityWindow> windows = new ArrayList<>();
        workingHours.sort(Comparator.comparing(WorkingHours::getStartTime));

        for (WorkingHours wh : workingHours) {
            LocalDateTime intervalStart = day.atTime(wh.getStartTime());
            LocalDateTime intervalEnd = day.atTime(wh.getEndTime());

            LocalDateTime cursor = intervalStart;
            for (Appointment a : appointments) {
                if (!a.getEndAt().isAfter(cursor)) {
                    continue;
                }
                if (!a.getStartAt().isBefore(intervalEnd)) {
                    break;
                }
                addWindowIfFits(windows, cursor, a.getStartAt(), durationMinutes);
                cursor = a.getEndAt();
            }
            addWindowIfFits(windows, cursor, intervalEnd, durationMinutes);
        }

        return windows;
    }

    private void addWindowIfFits(List<AvailabilityWindow> windows, LocalDateTime gapStart,
                                 LocalDateTime gapEnd, int durationMinutes) {
        LocalDateTime latestStart = gapEnd.minusMinutes(durationMinutes);
        if (!latestStart.isBefore(gapStart)) {
            windows.add(new AvailabilityWindow(gapStart, latestStart));
        }
    }

}
