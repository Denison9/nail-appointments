package io.github.denison9.nailappointments.technician;

public record TechnicianResponse(Long id, String displayName) {

    public static TechnicianResponse from(Technician technician){
        return new TechnicianResponse(
                technician.getId(),
                technician.getDisplayName()
        );
    }

}
