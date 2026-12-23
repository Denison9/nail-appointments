package io.github.denison9.nailappointments.availability;

import io.github.denison9.nailappointments.appointment.Appointment;
import io.github.denison9.nailappointments.appointment.AppointmentService;
import io.github.denison9.nailappointments.exception.BusinessRuleException;
import io.github.denison9.nailappointments.exception.NotFoundException;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import io.github.denison9.nailappointments.workinghours.WorkingHours;
import io.github.denison9.nailappointments.workinghours.WorkingHoursRepository;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AvailabilityService {

    private static final int MINUTE_STEP = 5;

    private final TechnicianRepository technicianRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final AppointmentService appointmentService;
    private final Clock clock;

    public AvailabilityService(TechnicianRepository technicianRepository, WorkingHoursRepository workingHoursRepository, AppointmentService appointmentService, Clock clock) {
        this.technicianRepository = technicianRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.appointmentService = appointmentService;
        this.clock = clock;
    }

    public List<AvailabilityWindow> findWindows(Long shopId, Long technicianId, LocalDate day, int durationMinutes,
                                                Long excludeAppointmentId) {
        if (durationMinutes <= 0) {
            throw new BusinessRuleException("Η διάρκεια πρέπει να είναι μεγαλύτερη από 0 λεπτά.");
        }
        technicianRepository.findByIdAndShopId(technicianId, shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε."));
        List<WorkingHours> workingHours = new ArrayList<>(
                workingHoursRepository.findByTechnicianIdAndDayOfWeek(technicianId, day.getDayOfWeek()));
        List<Appointment> appointments = appointmentService.findForDay(shopId, day, technicianId).stream()
                .filter(a -> excludeAppointmentId == null || !excludeAppointmentId.equals(a.getId()))
                .toList();

        LocalDateTime earliestStart = earliestStart();
        List<AvailabilityWindow> windows = new ArrayList<>();
        workingHours.sort(Comparator.comparing(WorkingHours::getStartTime));

        for (WorkingHours wh : workingHours) {
            LocalDateTime intervalStart = day.atTime(wh.getStartTime());
            LocalDateTime intervalEnd = day.atTime(wh.getEndTime());

            LocalDateTime cursor = intervalStart.isAfter(earliestStart) ? intervalStart : earliestStart;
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

    private LocalDateTime earliestStart() {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        return now.plusMinutes(MINUTE_STEP - now.getMinute() % MINUTE_STEP);
    }

    private void addWindowIfFits(List<AvailabilityWindow> windows, LocalDateTime gapStart,
                                 LocalDateTime gapEnd, int durationMinutes) {
        LocalDateTime latestStart = gapEnd.minusMinutes(durationMinutes);
        if (!latestStart.isBefore(gapStart)) {
            windows.add(new AvailabilityWindow(gapStart, latestStart));
        }
    }

}
