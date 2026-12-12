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
import com.ticketing.security.AuthSession;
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
 * Runs a ticketing session: creates the shared {@link TicketPool}, starts the simulated
 * vendor (producer) and customer (consumer) threads, lets real logged-in vendors and
 * customers release and buy tickets, and streams live updates to the frontend.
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
    private final Map<String, AtomicInteger> purchasesByCustomer = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> releasesByVendor = new ConcurrentHashMap<>();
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

    // ---------------------------------------------------------------- lifecycle (admin)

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
        addLog(LogEvent.system("Session started: %d simulated vendors, %d simulated customers, %d tickets"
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
        addLog(LogEvent.system("Session stopped by admin"));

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

    // ---------------------------------------------------------------- real users

    /** A logged-in vendor releases one ticket into the pool. */
    public Ticket releaseByUser(AuthSession user) {
        TicketPool current = requireRunningPool();
        Ticket ticket = current.tryReleaseTicket(user.username());
        if (ticket == null) {
            TicketPool.PoolSnapshot snap = current.snapshot();
            if (snap.remainingToRelease() <= 0) {
                throw new IllegalStateException("All tickets for this event have already been released");
            }
            throw new IllegalStateException("The pool is full. Wait for customers to buy some tickets.");
        }
        releasesByVendor.computeIfAbsent(user.username(), k -> new AtomicInteger()).incrementAndGet();
        addLog(new LogEvent(Instant.now(), "RELEASED",
                "%s (vendor) released ticket #%d".formatted(user.username(), ticket.getId()), ticket.getId()));
        publishStatus(getStatus());
        return ticket;
    }

    /** A logged-in customer buys one ticket from the pool. */
    public Ticket purchaseByUser(AuthSession user) {
        TicketPool current = requireRunningPool();
        Ticket ticket = current.tryPurchaseTicket(user.username());
        if (ticket == null) {
            if (current.isSoldOut()) {
                throw new IllegalStateException("Sorry, the event is sold out");
            }
            throw new IllegalStateException("No tickets in the pool right now. Try again in a moment.");
        }
        saveSale(ticket);
        purchasesByCustomer.computeIfAbsent(user.username(), k -> new AtomicInteger()).incrementAndGet();
        addLog(new LogEvent(Instant.now(), "PURCHASED",
                "%s (customer) bought ticket #%d".formatted(user.username(), ticket.getId()), ticket.getId()));
        markCompletedIfSoldOut();
        publishStatus(getStatus());
        return ticket;
    }

    public List<Ticket> getTicketsBoughtBy(String customerName) {
        return ticketRepository.findByCustomerNameOrderBySoldAtDesc(customerName);
    }

    public List<Ticket> getSoldTicketsReleasedBy(String vendorName) {
        return ticketRepository.findByVendorNameOrderBySoldAtDesc(vendorName);
    }

    public int getReleaseCount(String vendorName) {
        AtomicInteger count = releasesByVendor.get(vendorName);
        return count == null ? 0 : count.get();
    }

    private TicketPool requireRunningPool() {
        TicketPool current = this.pool;
        if (state != State.RUNNING || current == null) {
            throw new IllegalStateException("Ticket sales are not open right now. Please wait for the admin to start a session.");
        }
        return current;
    }

    // ---------------------------------------------------------------- completion

    /** Waits for every simulated worker of a session to finish, then checks if it is sold out. */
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
            if (sessionId == id) {
                markCompletedIfSoldOut();
            }
        }, "session-watcher-" + id);
        watcher.setDaemon(true);
        watcher.start();
    }

    private synchronized void markCompletedIfSoldOut() {
        TicketPool current = this.pool;
        if (state == State.RUNNING && current != null && current.isSoldOut()) {
            state = State.COMPLETED;
            endedAt = Instant.now();
            addLog(LogEvent.system("All tickets sold - session completed"));
            publishStatus(getStatus());
        }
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

    private void saveSale(Ticket ticket) {
        try {
            ticketRepository.save(ticket);
        } catch (RuntimeException e) {
            log.warn("Could not save ticket {}: {}", ticket.getId(), e.getMessage());
        }
    }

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

    private static Map<String, Integer> toSortedMap(Map<String, AtomicInteger> source) {
        Map<String, Integer> result = new TreeMap<>();
        source.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }

    /** Receives events from the simulated worker threads of one session. */
    private final class SessionListener implements TicketEventListener {
        private final long id;

        SessionListener(long id) {
            this.id = id;
        }

        @Override
        public void onTicketReleased(String vendorName, Ticket ticket) {
            if (id != sessionId) return;
            releasesByVendor.computeIfAbsent(vendorName, k -> new AtomicInteger()).incrementAndGet();
            addLog(new LogEvent(Instant.now(), "RELEASED",
                    "%s released ticket #%d".formatted(vendorName, ticket.getId()), ticket.getId()));
        }

        @Override
        public void onTicketPurchased(String customerName, Ticket ticket) {
            if (id != sessionId) return;
            saveSale(ticket);
            purchasesByCustomer.computeIfAbsent(customerName, k -> new AtomicInteger()).incrementAndGet();
            addLog(new LogEvent(Instant.now(), "PURCHASED",
                    "%s bought ticket #%d".formatted(customerName, ticket.getId()), ticket.getId()));
        }
    }
}
