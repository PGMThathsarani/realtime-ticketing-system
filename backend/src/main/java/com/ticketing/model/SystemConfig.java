package com.ticketing.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Settings for one ticketing session, sent from the frontend.
 *
 * @param eventName          name of the event tickets are sold for
 * @param ticketPrice        price of each ticket
 * @param totalTickets       how many tickets vendors release in total
 * @param maxTicketCapacity  how many tickets the pool can hold at once
 * @param releaseIntervalMs  how long each vendor waits between releasing tickets
 * @param purchaseIntervalMs how long each customer waits between purchases
 * @param vendorCount        number of simulated vendor (producer) threads, 0 = only real vendors
 * @param customerCount      number of simulated customer (consumer) threads, 0 = only real customers
 */
public record SystemConfig(
        @NotBlank String eventName,
        @NotNull @DecimalMin("0.00") BigDecimal ticketPrice,
        @Min(1) @Max(100_000) int totalTickets,
        @Min(1) @Max(10_000) int maxTicketCapacity,
        @Min(0) @Max(60_000) long releaseIntervalMs,
        @Min(0) @Max(60_000) long purchaseIntervalMs,
        @Min(0) @Max(50) int vendorCount,
        @Min(0) @Max(100) int customerCount
) {

    public static SystemConfig defaults() {
        return new SystemConfig("Colombo Music Festival", new BigDecimal("2500.00"),
                200, 20, 800, 1200, 3, 5);
    }

    @JsonIgnore
    @AssertTrue(message = "maxTicketCapacity must not be larger than totalTickets")
    public boolean isCapacityValid() {
        return maxTicketCapacity <= totalTickets;
    }
}
