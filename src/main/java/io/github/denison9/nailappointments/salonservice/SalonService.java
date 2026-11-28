package io.github.denison9.nailappointments.salonservice;

import io.github.denison9.nailappointments.shop.Shop;
import jakarta.persistence.*;

@Entity
public class SalonService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(nullable = false)
    private String name;
    private int defaultDurationMinutes;
    private boolean active;

    protected SalonService(){

    }

    public SalonService(Shop shop, String name, int defaultDurationMinutes) {
        this.shop = shop;
        this.name = name;
        this.defaultDurationMinutes = defaultDurationMinutes;
        this.active= true;
    }

    public Long getId() {
        return id;
    }

    public Shop getShop() {
        return shop;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getDefaultDurationMinutes() {
        return defaultDurationMinutes;
    }

    public void setDefaultDurationMinutes(int defaultDurationMinutes) {
        this.defaultDurationMinutes = defaultDurationMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
