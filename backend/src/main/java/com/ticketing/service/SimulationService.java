package com.ticketing.service;

import com.ticketing.core.Customer;
import com.ticketing.core.TicketEventListener;
import com.ticketing.core.TicketPool;
import com.ticketing.core.Vendor;
import com.ticketing.dto.LogEvent;
import com.ticketing.dto.StatusResponse;
import com.ticketing.model.SystemConfig;
import com.ticketing.model.Ticket;
import com.ticketing.repository.TicketRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Runs a ticketing session: creates the shared {@link TicketPool}, starts the vendor
 * (producer) and customer (consumer) threads, and streams live updates to the frontend.
 */
@Service
public class SimulationService {

    public enum State { IDLE, RUNNING, STOPPED, COMPLETED }

    private static final Logger log = LoggerFactory.getLogger(SimulationService.class);
    private static final int MAX_LOGS = 200;

    private final SimpMessagingTemplate messaging;
    private final TicketRepository ticketRepository;

    private volatile SystemConfig config = SystemConfig.defaults();
    private volatile State state = State.IDLE;
    private volatile TicketPool pool;
    private volatile long sessionId = 0;
    private volatile Instant startedAt;
    private volatile Instant endedAt;

    private final List<Thread> workers = new ArrayList<>();
    private final Map<Integer, AtomicInteger> purchasesByCustomer = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> releasesByVendor = new ConcurrentHashMap<>();
    private final Deque<LogEvent> recentLogs = new ArrayDeque<>();

    public SimulationService(SimpMessagingTemplate messaging, TicketRepository ticketRepository) {
        this.messaging = messaging;
        this.ticketRepository = ticketRepository;
    }

    // ---------------------------------------------------------------- configuration

    public SystemConfig getConfig() {
        return config;
    }

    public synchronized SystemConfig updateConfig(SystemConfig newConfig) {
        if (state == State.RUNNING) {
            throw new IllegalStateException("Stop the running session before changing the configuration");
        }
        this.config = newConfig;
        addLog(LogEvent.system("Configuration updated"));
        return newConfig;
    }

    // ---------------------------------------------------------------- lifecycle

    public synchronized StatusResponse start() {
        if (state == State.RUNNING) {
            throw new IllegalStateException("A session is already running");
        }
        clearSessionData();

        final long id = ++sessionId;
        final SystemConfig cfg = this.config;
        pool = new TicketPool(cfg.eventName(), cfg.ticketPrice(), cfg.totalTickets(), cfg.maxTicketCapacity());
        TicketEventListener listener = new SessionListener(id);

        for (int i = 1; i <= cfg.vendorCount(); i++) {
            workers.add(new Thread(new Vendor(i, pool, cfg.releaseIntervalMs(), listener), "vendor-" + i));
        }
        for (int i = 1; i <= cfg.customerCount(); i++) {
            workers.add(new Thread(new Customer(i, pool, cfg.purchaseIntervalMs(), listener), "customer-" + i));
        }

        state = State.RUNNING;
        startedAt = Instant.now();
        endedAt = null;
        addLog(LogEvent.system("Session started: %d vendors, %d customers, %d tickets"
                .formatted(cfg.vendorCount(), cfg.customerCount(), cfg.totalTickets())));

        List<Thread> sessionWorkers = List.copyOf(workers);
        sessionWorkers.forEach(Thread::start);
        startCompletionWatcher(id, sessionWorkers);

        StatusResponse status = getStatus();
        publishStatus(status);
        return status;
    }

    public synchronized StatusResponse stop() {
        if (state != State.RUNNING) {
            throw new IllegalStateException("No session is running");
        }
        state = State.STOPPED;
        endedAt = Instant.now();
        pool.close();
        workers.forEach(Thread::interrupt);
        addLog(LogEvent.system("Session stopped by user"));

        StatusResponse status = getStatus();
        publishStatus(status);
        return status;
    }

    public synchronized StatusResponse reset() {
        if (state == State.RUNNING) {
            stop();
        }
        sessionId++; // ignore late events from old threads
        clearSessionData();
        pool = null;
        state = State.IDLE;
        startedAt = null;
        endedAt = null;
        addLog(LogEvent.system("System reset"));

        StatusResponse status = getStatus();
        publishStatus(status);
        return status;
    }

    /** Waits for every worker of a session to finish and then marks it COMPLETED. */
    private void startCompletionWatcher(long id, List<Thread> sessionWorkers) {
        Thread watcher = new Thread(() -> {
            for (Thread t : sessionWorkers) {
                try {
                    t.join();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            synchronized (this) {
                if (sessionId == id && state == State.RUNNING) {
                    state = State.COMPLETED;
                    endedAt = Instant.now();
                    addLog(LogEvent.system("All tickets sold - session completed"));
                    publishStatus(getStatus());
                }
            }
        }, "session-watcher-" + id);
        watcher.setDaemon(true);
        watcher.start();
    }

    private void clearSessionData() {
        workers.clear();
        purchasesByCustomer.clear();
        releasesByVendor.clear();
        synchronized (recentLogs) {
            recentLogs.clear();
        }
        ticketRepository.deleteAllInBatch();
    }

    @PreDestroy
    public synchronized void shutdown() {
        if (state == State.RUNNING) {
            pool.close();
            workers.forEach(Thread::interrupt);
        }
    }

    // ---------------------------------------------------------------- status

    public StatusResponse getStatus() {
        SystemConfig cfg = this.config;
        TicketPool current = this.pool;
        TicketPool.PoolSnapshot snap = current != null
                ? current.snapshot()
                : new TicketPool.PoolSnapshot(0, 0, 0, cfg.totalTickets(), cfg.maxTicketCapacity(), 0);

        long elapsed = 0;
        if (startedAt != null) {
            Instant end = endedAt != null ? endedAt : Instant.now();
            elapsed = end.toEpochMilli() - startedAt.toEpochMilli();
        }

        return new StatusResponse(
                state.name(),
                cfg.eventName(),
                snap.totalTickets(),
                snap.maxCapacity(),
                snap.available(),
                snap.released(),
                snap.sold(),
                snap.remainingToRelease(),
                snap.peakSize(),
                cfg.vendorCount(),
                cfg.customerCount(),
                elapsed,
                toSortedMap(purchasesByCustomer),
                toSortedMap(releasesByVendor));
    }

    public List<LogEvent> getRecentLogs() {
        synchronized (recentLogs) {
            return new ArrayList<>(recentLogs);
        }
    }

    public List<Ticket> getRecentSales() {
        return ticketRepository.findTop20ByOrderBySoldAtDesc();
    }

    /** Pushes the live status to all connected dashboards twice a second. */
    @Scheduled(fixedRate = 500)
    public void broadcastStatus() {
        publishStatus(getStatus());
    }

    // ---------------------------------------------------------------- helpers

    private void publishStatus(StatusResponse status) {
        messaging.convertAndSend("/topic/status", status);
    }

    private void addLog(LogEvent event) {
        synchronized (recentLogs) {
            recentLogs.addFirst(event);
            while (recentLogs.size() > MAX_LOGS) {
                recentLogs.removeLast();
            }
        }
        messaging.convertAndSend("/topic/logs", event);
    }

    private static Map<Integer, Integer> toSortedMap(Map<Integer, AtomicInteger> source) {
        Map<Integer, Integer> result = new TreeMap<>();
        source.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }

    /** Receives events from the worker threads of one session. */
    private final class SessionListener implements TicketEventListener {
        private final long id;

        SessionListener(long id) {
            this.id = id;
        }

        @Override
        public void onTicketReleased(int vendorId, Ticket ticket) {
            if (id != sessionId) return;
            releasesByVendor.computeIfAbsent(vendorId, k -> new AtomicInteger()).incrementAndGet();
            addLog(new LogEvent(Instant.now(), "RELEASED",
                    "Vendor %d released ticket #%d".formatted(vendorId, ticket.getId()), ticket.getId()));
        }

        @Override
        public void onTicketPurchased(int customerId, Ticket ticket) {
            if (id != sessionId) return;
            try {
                ticketRepository.save(ticket);
            } catch (RuntimeException e) {
                log.warn("Could not save ticket {}: {}", ticket.getId(), e.getMessage());
            }
            purchasesByCustomer.computeIfAbsent(customerId, k -> new AtomicInteger()).incrementAndGet();
            addLog(new LogEvent(Instant.now(), "PURCHASED",
                    "Customer %d bought ticket #%d".formatted(customerId, ticket.getId()), ticket.getId()));
        }
    }
}
