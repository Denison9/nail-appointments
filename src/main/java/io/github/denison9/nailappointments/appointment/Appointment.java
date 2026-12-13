package io.github.denison9.nailappointments.appointment;

import io.github.denison9.nailappointments.client.Client;
import io.github.denison9.nailappointments.exception.AppointmentAlreadyCancelledException;
import io.github.denison9.nailappointments.salonservice.SalonService;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.technician.Technician;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "technician_id", nullable = false)
    private Technician technician;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shop_id", nullable = false)
    private Shop shop;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @Column(nullable = false)
    private LocalDateTime startAt;

    @Column(nullable = false)
    private LocalDateTime endAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private Technician createdBy;

    private LocalDateTime cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "cancelled_by_id")
    private Technician cancelledBy;

    @ManyToMany
    @JoinTable(
            name = "appointment_salon_service",
            joinColumns = @JoinColumn(name = "appointment_id"),
            inverseJoinColumns = @JoinColumn(name = "service_id"))
    private Set<SalonService> services = new HashSet<>();

    // Optimistic locking: κάθε UPDATE γίνεται «... WHERE id = ? AND version = ?».
    // Αν άλλη τεχνήτρια άλλαξε το ραντεβού στο μεταξύ, ενημερώνονται 0 γραμμές
    // και το Hibernate πετάει εξαίρεση αντί να γράψει από πάνω.
    @Version
    private Long version;


    public Appointment(Technician technician, Client client, LocalDateTime startAt, LocalDateTime endAt,
                       Technician createdBy, Set<SalonService> services, LocalDateTime createdAt) {
        this.technician = technician;
        this.shop = technician.getShop();
        this.client = client;
        this.startAt = startAt;
        this.endAt = endAt;
        this.createdBy = createdBy;
        this.status = AppointmentStatus.ACTIVE;
        this.createdAt = createdAt;
        this.services.addAll(services);
    }

    protected Appointment(){

    }

    public Long getId() {
        return id;
    }

    public Technician getTechnician() {
        return technician;
    }

    public Shop getShop() {
        return shop;
    }

    public Client getClient() {
        return client;
    }

    public LocalDateTime getStartAt() {
        return startAt;
    }

    public LocalDateTime getEndAt() {
        return endAt;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Technician getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public Technician getCancelledBy() {
        return cancelledBy;
    }

    public Set<SalonService> getServices() {
        return services;
    }

    public Long getVersion() {
        return version;
    }

    public void cancel(Technician technician, LocalDateTime cancelledAt) {
        if (this.status == AppointmentStatus.CANCELLED){
            throw new AppointmentAlreadyCancelledException("Το ραντεβού έχει ήδη ακυρωθεί");
        }
        this.status = AppointmentStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
        this.cancelledBy = technician;
    }
}
