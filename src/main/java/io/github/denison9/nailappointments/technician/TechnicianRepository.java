package io.github.denison9.nailappointments.technician;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {
    Optional<Technician> findByUsername(String username);

    Optional<Technician> findByIdAndShopId(Long id, Long shopId);

    List<Technician> findByShopIdOrderByDisplayNameAsc(Long shopId);
}
