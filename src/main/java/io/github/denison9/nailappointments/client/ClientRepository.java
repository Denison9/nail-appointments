package io.github.denison9.nailappointments.client;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {

    Optional<Client> findByIdAndShopId(Long id, Long shopId);

    @Query("select c from Client c " +
            "where c.shop.id = :shopId " +
            "and (lower(c.fullName) like lower(concat('%', :q, '%')) " +
            "or c.phone like concat('%', :q, '%')) " +
            "order by c.fullName")
    List<Client> search(@Param("shopId") Long shopId, @Param("q") String q);
}
