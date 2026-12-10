package com.ticketing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A single ticket. Created by a Vendor (producer), bought by a Customer (consumer).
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
    private int vendorId;

    private Integer customerId;

    @Column(nullable = false)
    private Instant releasedAt;

    private Instant soldAt;

    protected Ticket() {
        // required by JPA
    }

    public Ticket(Long id, String eventName, BigDecimal price, int vendorId) {
        this.id = id;
        this.eventName = eventName;
        this.price = price;
        this.vendorId = vendorId;
        this.releasedAt = Instant.now();
    }

    public void markSold(int customerId) {
        this.customerId = customerId;
        this.soldAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getEventName() { return eventName; }
    public BigDecimal getPrice() { return price; }
    public int getVendorId() { return vendorId; }
    public Integer getCustomerId() { return customerId; }
    public Instant getReleasedAt() { return releasedAt; }
    public Instant getSoldAt() { return soldAt; }
}
