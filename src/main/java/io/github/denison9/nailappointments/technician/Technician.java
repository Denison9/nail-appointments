package io.github.denison9.nailappointments.technician;

import io.github.denison9.nailappointments.shop.Shop;
import jakarta.persistence.*;

@Entity
public class Technician {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(nullable = false)
    private String displayName;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String passwordHash;


    public Technician(Shop shop, String displayName, String username, String passwordHash){
        this.shop= shop;
        this.displayName= displayName;
        this.username= username;
        this.passwordHash= passwordHash;
    }

    protected Technician(){

    }

    public Long getId() {
        return id;
    }

    public Shop getShop() {
        return shop;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }
}