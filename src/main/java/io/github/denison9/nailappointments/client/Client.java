package io.github.denison9.nailappointments.client;

import io.github.denison9.nailappointments.shop.Shop;
import jakarta.persistence.*;

@Entity
@Table(indexes = @Index(columnList = "shop_id, phone"))
public class Client {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @Column(nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String phone;



    public Client(Shop shop, String fullName, String phone) {
        this.shop = shop;
        this.fullName = fullName;
        this.phone = phone;
    }

    protected Client(){

    }

    public Long getId() {
        return id;
    }

    public Shop getShop() {
        return shop;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
