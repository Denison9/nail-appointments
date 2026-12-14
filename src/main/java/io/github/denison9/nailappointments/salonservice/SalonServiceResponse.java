package io.github.denison9.nailappointments.salonservice;

public record SalonServiceResponse(Long id, String name, int defaultDurationMinutes) {

    public static SalonServiceResponse from(SalonService salonService){
        return new SalonServiceResponse(
                salonService.getId(),
                salonService.getName(),
                salonService.getDefaultDurationMinutes()
        );
    }

}
