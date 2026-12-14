package io.github.denison9.nailappointments.technician;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TechnicianService {

    private final TechnicianRepository technicianRepository;

    public TechnicianService(TechnicianRepository technicianRepository) {
        this.technicianRepository = technicianRepository;
    }

    public List<Technician> show(Long shopId){
        return technicianRepository.findByShopIdOrderByDisplayNameAsc(shopId);
    }

}
