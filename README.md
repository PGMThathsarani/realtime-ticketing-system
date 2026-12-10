# 🎟️ Real-Time Event Ticketing System

A full-stack ticketing system where **multiple vendors release tickets** and **multiple customers buy them at the same time**.
It is built on the classic **Producer-Consumer** concurrency pattern: a thread-safe shared ticket pool makes sure
no ticket is ever sold twice and the system never oversells, even with dozens of threads running together.

The React dashboard updates **live over WebSocket**, so you can watch tickets flow through the pool in real time.

![Tech](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-green) ![React](https://img.shields.io/badge/React-18-blue) ![WebSocket](https://img.shields.io/badge/WebSocket-STOMP-purple)

> 📸 *Add a screenshot or GIF of the dashboard here (e.g. `docs/screenshot.png`).*

---

## ✨ Features

- **Multi-threaded Producer-Consumer engine**: each vendor and each customer runs on its own thread
- **Thread-safe ticket pool** using `synchronized`, `wait()` and `notifyAll()`
  - vendors wait when the pool is full
  - customers wait when the pool is empty
  - no race conditions, no duplicate sales, no overselling
- **Real-time dashboard** with WebSocket (STOMP): live counts, pool fill meter, per-customer and per-vendor charts, activity feed
- **REST API** to configure, start, stop and reset sessions
- **Input validation** with clear error messages (Bean Validation)
- **Sold tickets saved to a database** (H2 with Spring Data JPA)
- **Automated tests**, including a stress test with 8 vendors, 20 customers and 5,000 tickets
- **Docker + Docker Compose** to run everything with one command

---

## 🏗️ Architecture

```
┌──────────────────────┐     REST (JSON)      ┌──────────────────────────────────────┐
│   React Dashboard    │ ───────────────────▶ │          Spring Boot Backend         │
│  (Vite, STOMP.js)    │                      │                                      │
│                      │ ◀─────────────────── │  SimulationService                   │
│  • Config form       │  WebSocket /ws       │     │                                │
│  • Live stats        │  /topic/status       │     ├─ Vendor threads  (producers) ─┐│
│  • Activity feed     │  /topic/logs         │     │                               ▼│
│  • Charts & sales    │                      │     │                         TicketPool (shared,
└──────────────────────┘                      │     │                          synchronized buffer)
                                              │     ├─ Customer threads (consumers) ◀┘│
                                              │     │                                │
                                              │     └─ TicketRepository ──▶ H2 database
                                              └──────────────────────────────────────┘
```

### How the Producer-Consumer model works

```java
public synchronized Ticket releaseTicket(int vendorId) throws InterruptedException {
    while (tickets.size() >= maxCapacity && !closed && releasedCount < totalTickets) {
        wait();                       // pool full -> vendor waits
    }
    ...
    tickets.addLast(ticket);
    notifyAll();                      // wake up waiting customers
}

public synchronized Ticket purchaseTicket(int customerId) throws InterruptedException {
    while (tickets.isEmpty() && !closed && releasedCount < totalTickets) {
        wait();                       // pool empty -> customer waits
    }
    ...
    Ticket ticket = tickets.pollFirst();
    notifyAll();                      // wake up waiting vendors
}
```

The condition check and the update happen inside the **same synchronized block**, so no two threads can ever take the same ticket.

---

## 📁 Project structure

```
realtime-ticketing-system/
├── backend/                         Spring Boot (Java 17, Maven)
│   └── src/main/java/com/ticketing/
│       ├── core/        TicketPool, Vendor, Customer  ← concurrency logic
│       ├── service/     SimulationService             ← thread lifecycle + live updates
│       ├── controller/  REST endpoints + error handling
│       ├── config/      CORS + WebSocket setup
│       ├── model/       Ticket (JPA entity), SystemConfig
│       ├── dto/         StatusResponse, LogEvent
│       └── repository/  TicketRepository
├── frontend/                        React 18 + Vite
│   └── src/
│       ├── components/  ConfigForm, StatsCards, PoolMeter, ActivityLog, ...
│       ├── api.js       REST client
│       └── useLiveUpdates.js  WebSocket hook
└── docker-compose.yml
```

---

## 🚀 Run it locally

### Requirements
- **Java 17+**
- **Maven 3.9+** (or open the `backend` folder in IntelliJ IDEA, which has Maven built in)
- **Node.js 18+**

### 1. Start the backend
```bash
cd backend
mvn spring-boot:run
```
Backend runs on **http://localhost:8080**

### 2. Start the frontend (new terminal)
```bash
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173**, press **Start** and watch the tickets move.

### Run the tests
```bash
cd backend
mvn test
```

### Or run everything with Docker
```bash
docker compose up --build
```
Frontend: http://localhost:3000 · Backend: http://localhost:8080

---

## 🔌 REST API

| Method | Endpoint                     | Description                              |
|--------|------------------------------|------------------------------------------|
| GET    | `/api/config`                | Get current configuration                |
| PUT    | `/api/config`                | Update configuration (validated)         |
| POST   | `/api/simulation/start`      | Start vendor and customer threads        |
| POST   | `/api/simulation/stop`       | Stop all threads safely                  |
| POST   | `/api/simulation/reset`      | Clear all data                           |
| GET    | `/api/simulation/status`     | Live counts (released, sold, in pool...) |
| GET    | `/api/simulation/logs`       | Recent activity                          |
| GET    | `/api/tickets/recent`        | Last 20 sold tickets from the database   |

**WebSocket:** connect to `ws://localhost:8080/ws` (STOMP) and subscribe to `/topic/status` and `/topic/logs`.

Example configuration:
```json
{
  "eventName": "Colombo Music Festival",
  "ticketPrice": 2500,
  "totalTickets": 200,
  "maxTicketCapacity": 20,
  "releaseIntervalMs": 800,
  "purchaseIntervalMs": 1200,
  "vendorCount": 3,
  "customerCount": 5
}
```

H2 database console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:ticketingdb`, user `sa`, no password)

---

## 🧪 Tests

- `TicketPoolTest`
  - **Stress test**: 8 vendors + 20 customers + 5,000 tickets, checks every ticket is sold **exactly once** and the pool never goes over capacity
  - vendor blocks when the pool is full, customer blocks when it is empty and wakes when a ticket arrives
  - stopping wakes all waiting threads (no stuck threads)
- `SimulationControllerTest`: full session through the REST API, validation errors, wrong-state errors

---

## 🔮 Possible improvements

- User accounts and login (Spring Security + JWT)
- VIP customers with priority purchasing (`PriorityBlockingQueue`)
- PostgreSQL / MySQL instead of in-memory H2
- Deploy online (Render, Railway or AWS)

---

## 👤 Author

Maneesha Thathsarani· [LinkedIn](https://www.linkedin.com/in/maneesha-thathsarani-362430340/edit/intro/) · [GitHub](https://github.com/PGMThathsarani)
