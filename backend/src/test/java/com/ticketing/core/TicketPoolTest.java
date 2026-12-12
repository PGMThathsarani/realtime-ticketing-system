package com.ticketing.core;

import com.ticketing.model.Ticket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TicketPoolTest {

    private static TicketPool newPool(int total, int capacity) {
        return new TicketPool("Test Event", new BigDecimal("1000"), total, capacity);
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.SECONDS)
    void manyVendorsAndCustomers_sellEveryTicketExactlyOnce() throws Exception {
        int total = 5_000;
        int capacity = 25;
        TicketPool pool = newPool(total, capacity);

        Set<Long> soldIds = ConcurrentHashMap.newKeySet();
        AtomicInteger duplicates = new AtomicInteger();
        TicketEventListener listener = new TicketEventListener() {
            @Override public void onTicketReleased(String vendorName, Ticket ticket) { }
            @Override public void onTicketPurchased(String customerName, Ticket ticket) {
                if (!soldIds.add(ticket.getId())) duplicates.incrementAndGet();
            }
        };

        List<Thread> threads = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            threads.add(new Thread(new Vendor(i, pool, 0, listener)));
        }
        for (int i = 1; i <= 20; i++) {
            threads.add(new Thread(new Customer(i, pool, 0, listener)));
        }
        threads.forEach(Thread::start);
        for (Thread t : threads) t.join();

        TicketPool.PoolSnapshot snap = pool.snapshot();
        assertEquals(total, snap.released(), "every ticket should be released");
        assertEquals(total, snap.sold(), "every ticket should be sold");
        assertEquals(0, snap.available());
        assertEquals(total, soldIds.size());
        assertEquals(0, duplicates.get(), "no ticket may be sold twice");
        assertTrue(snap.peakSize() <= capacity, "pool must never exceed its capacity");
        assertTrue(pool.isSoldOut());
    }

    @Test
    @Timeout(5)
    void vendorWaitsWhenPoolIsFull() throws Exception {
        TicketPool pool = newPool(10, 2);
        pool.releaseTicket("V1");
        pool.releaseTicket("V1");

        Thread vendor = new Thread(new Vendor(1, pool, 0, TicketEventListener.NO_OP));
        vendor.start();
        Thread.sleep(200);
        assertEquals(Thread.State.WAITING, vendor.getState(), "vendor should block on a full pool");
        assertEquals(2, pool.snapshot().available());

        pool.close();
        vendor.join();
    }

    @Test
    @Timeout(5)
    void customerWaitsWhenPoolIsEmpty_andWakesWhenTicketArrives() throws Exception {
        TicketPool pool = newPool(1, 1);
        List<Ticket> bought = new ArrayList<>();

        Thread customer = new Thread(() -> {
            try {
                bought.add(pool.purchaseTicket("C7"));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        customer.start();
        Thread.sleep(200);
        assertEquals(Thread.State.WAITING, customer.getState(), "customer should block on an empty pool");

        pool.releaseTicket("V3");
        customer.join();
        assertEquals(1, bought.size());
        assertEquals("C7", bought.get(0).getCustomerName());
    }

    @Test
    void releaseReturnsNullAfterAllTicketsReleased() throws Exception {
        TicketPool pool = newPool(2, 5);
        pool.releaseTicket("V1");
        pool.releaseTicket("V1");
        assertNull(pool.releaseTicket("V1"));
        assertEquals(2, pool.snapshot().released());
    }

    @Test
    void purchaseReturnsNullWhenSoldOut() throws Exception {
        TicketPool pool = newPool(1, 1);
        pool.releaseTicket("V1");
        pool.purchaseTicket("C1");
        assertNull(pool.purchaseTicket("C2"));
    }

    @Test
    void tryMethodsNeverBlock() {
        TicketPool pool = newPool(3, 2);
        assertNull(pool.tryPurchaseTicket("alice"), "empty pool -> no ticket, no waiting");
        assertEquals(1L, pool.tryReleaseTicket("bob").getId());
        assertEquals(2L, pool.tryReleaseTicket("bob").getId());
        assertNull(pool.tryReleaseTicket("bob"), "full pool -> no ticket, no waiting");
        Ticket t = pool.tryPurchaseTicket("alice");
        assertEquals("alice", t.getCustomerName());
        assertEquals("bob", t.getVendorName());
        assertEquals(3L, pool.tryReleaseTicket("bob").getId());
        assertNull(pool.tryReleaseTicket("bob"), "all 3 tickets released");
        pool.tryPurchaseTicket("alice");
        pool.tryPurchaseTicket("alice");
        assertTrue(pool.isSoldOut());
    }

    @Test
    void closeStopsEverything() throws Exception {
        TicketPool pool = newPool(10, 5);
        pool.close();
        assertNull(pool.releaseTicket("V1"));
        assertNull(pool.purchaseTicket("C1"));
        assertFalse(pool.isSoldOut());
    }
}
