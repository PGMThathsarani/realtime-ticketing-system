package com.ticketing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A single ticket. Released by a vendor (producer), bought by a customer (consumer).
 * Vendors and customers can be simulated threads ("Vendor 1") or real logged-in users ("alice").
 * Sold tickets are saved to the database.
 */
@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    private Long id;

    @Column(nullable = false)
    private String eventName;

    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private String vendorName;

    private String customerName;

    @Column(nullable = false)
    private Instant releasedAt;

    private Instant soldAt;

    protected Ticket() {
        // required by JPA
    }

    public Ticket(Long id, String eventName, BigDecimal price, String vendorName) {
        this.id = id;
        this.eventName = eventName;
        this.price = price;
        this.vendorName = vendorName;
        this.releasedAt = Instant.now();
    }

    public void markSold(String customerName) {
        this.customerName = customerName;
        this.soldAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getEventName() { return eventName; }
    public BigDecimal getPrice() { return price; }
    public String getVendorName() { return vendorName; }
    public String getCustomerName() { return customerName; }
    public Instant getReleasedAt() { return releasedAt; }
    public Instant getSoldAt() { return soldAt; }
}
