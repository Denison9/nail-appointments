package io.github.denison9.nailappointments.salonservice;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SalonServiceRepository extends JpaRepository<SalonService, Long> {
    List<SalonService> findByShopIdAndActiveIsTrueOrderByNameAsc(Long shopId);
}
