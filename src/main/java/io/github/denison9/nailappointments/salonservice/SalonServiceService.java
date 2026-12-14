package io.github.denison9.nailappointments.salonservice;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SalonServiceService {

    private final SalonServiceRepository salonServiceRepository;


    public SalonServiceService(SalonServiceRepository salonServiceRepository) {
        this.salonServiceRepository = salonServiceRepository;
    }

    public List<SalonService> find(Long shopId) {
        return salonServiceRepository.findByShopIdAndActiveIsTrueOrderByNameAsc(shopId);
    }

}
