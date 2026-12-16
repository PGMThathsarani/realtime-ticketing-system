# 🎟️ Real-Time Event Ticketing System

A full-stack ticketing platform where **vendors release tickets** and **customers buy them at the same time**, with live updates.
It is built on the classic **Producer-Consumer** concurrency pattern: a thread-safe shared ticket pool makes sure
no ticket is ever sold twice and the system never oversells, even with dozens of threads and real users acting together.

Users **register and log in** as a **Customer** or **Vendor**, and an **Admin** controls the sale. The React dashboard updates **live over WebSocket**.

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green) ![React](https://img.shields.io/badge/React-18-blue) ![WebSocket](https://img.shields.io/badge/WebSocket-STOMP-purple) ![Vercel](https://img.shields.io/badge/Frontend-Vercel-black)

<!-- Add screenshots: save them in a "docs" folder and remove the comment marks below -->
<!--
![Login page](docs/login.png)
![Admin dashboard](docs/admin.png)
![Customer panel](docs/customer.png)
-->

---

## ✨ Features

### 🔐 Accounts and roles
| Role | How to get it | What they can do |
|------|---------------|------------------|
| **Admin** | Created automatically on first start | Configure the event, start / stop / reset the sale, see all registered users |
| **Vendor** (producer) | Register on the website | Release tickets into the shared pool, see which of their tickets sold |
| **Customer** (consumer) | Register on the website | Buy tickets from the pool, see "My tickets" |

- Passwords are **never stored in plain text**: salted **PBKDF2** hashing (built into Java)
- **Token-based login**: the frontend sends `Authorization: Bearer <token>` with each request
- **Role checks** on every endpoint with a custom `@RequireRole` annotation and a Spring `HandlerInterceptor`
- Admin accounts cannot be created from the website

### ⚙️ Concurrency engine
- **Multi-threaded Producer-Consumer**: each simulated vendor and customer runs on its own thread
- **Thread-safe ticket pool** using `synchronized`, `wait()` and `notifyAll()`
  - vendors wait when the pool is full
  - customers wait when the pool is empty
  - no race conditions, no duplicate sales, no overselling
- **Real users and simulated threads share the same pool**: a customer clicking *Buy* competes live with the simulated buyers

### 📊 Live dashboard
- WebSocket (STOMP) push updates: live counts, pool fill meter, per-customer and per-vendor charts, activity feed
- Recent sales read from the database

### 🧱 Engineering
- **REST API** with input validation (Bean Validation) and clear JSON error messages
- **Spring Data JPA + H2** (file-based, so users are kept after a restart)
- **Automated tests**: a stress test with 8 vendors, 20 customers and 5,000 tickets, plus API tests for login, roles and the full sale
- **Docker + Docker Compose** support

---

## 🏗️ Architecture

```
┌──────────────────────┐     REST (JSON)      ┌──────────────────────────────────────────┐
│   React Frontend     │ ───────────────────▶ │          Spring Boot Backend             │
│   (Vite, on Vercel)  │  Bearer token        │                                          │
│                      │ ◀─────────────────── │  AuthInterceptor  → checks login + role  │
│  • Login / Register  │  WebSocket /ws       │  SimulationService                       │
│  • Admin controls    │  /topic/status       │     ├─ Vendor threads (producers) ─┐     │
│  • Vendor panel      │  /topic/logs         │     ├─ Real vendors (website)  ────┤     │
│  • Customer panel    │                      │     │                              ▼     │
│  • Live charts       │                      │     │            TicketPool (synchronized)│
└──────────────────────┘                      │     ├─ Customer threads (consumers) ◀┤   │
                                              │     ├─ Real customers (website) ◀──┘     │
                                              │     └─ JPA repositories ──▶ H2 database  │
                                              └──────────────────────────────────────────┘
```

### How the Producer-Consumer model works

```java
public synchronized Ticket releaseTicket(String vendorName) throws InterruptedException {
    while (tickets.size() >= maxCapacity && !closed && releasedCount < totalTickets) {
        wait();                       // pool full -> vendor waits
    }
    ...
    tickets.addLast(ticket);
    notifyAll();                      // wake up waiting customers
}

public synchronized Ticket purchaseTicket(String customerName) throws InterruptedException {
    while (tickets.isEmpty() && !closed && releasedCount < totalTickets) {
        wait();                       // pool empty -> customer waits
    }
    ...
    Ticket ticket = tickets.pollFirst();
    notifyAll();                      // wake up waiting vendors
}
```

The condition check and the update happen inside the **same synchronized block**, so no two threads can ever take the same ticket.
Website users call non-blocking versions (`tryReleaseTicket`, `tryPurchaseTicket`) so a web request gets an answer straight away.

---

## 📁 Project structure

```
realtime-ticketing-system/
├── backend/                         Spring Boot (Java 17, Maven)
│   └── src/main/java/com/ticketing/
│       ├── core/        TicketPool, Vendor, Customer      ← concurrency logic
│       ├── security/    AuthService, AuthInterceptor,
│       │                PasswordHasher, @RequireRole       ← login and roles
│       ├── service/     SimulationService                  ← sale lifecycle + live updates
│       ├── controller/  Auth, Admin, Vendor, Customer, Simulation, Config
│       ├── config/      CORS, WebSocket, first admin account
│       ├── model/       Ticket, User, Role, SystemConfig
│       ├── dto/         Request / response objects
│       └── repository/  TicketRepository, UserRepository
├── frontend/                        React 18 + Vite
│   └── src/
│       ├── components/  AuthPage, Dashboard, VendorPanel, CustomerPanel,
│       │                UsersPanel, StatsCards, PoolMeter, ActivityLog, ...
│       ├── api.js       REST client (adds the login token)
│       ├── auth.js      Keeps the login in the browser
│       └── useLiveUpdates.js  WebSocket hook
└── docker-compose.yml
```

---

## 🚀 Run it locally

### Requirements
- **Java 17+**
- **Maven 3.9+** (or VS Code with the Java extension, or IntelliJ IDEA)
- **Node.js 18+**

### 1. Start the backend
```bash
cd backend
mvn spring-boot:run
```
Backend runs on **http://localhost:8080**. On first start it creates the admin account
(`admin` / `admin123`, set in `application.properties`; **change it before putting the app online**).

### 2. Start the frontend (new terminal)
```bash
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173**, log in as admin and press **Start sale**.
Register a customer in a private window and click **Buy ticket**.

### Run the tests
```bash
cd backend
mvn test
```

---

## 🌐 Live demo

The frontend is deployed on **Vercel**. The backend runs on my laptop and is exposed with a
**Cloudflare Tunnel**, so the live demo is available on request.
The login page has a **Server settings** box to point the site at the current backend address,
or the address can be passed in the link: `https://<site>.vercel.app/?api=https://<tunnel>.trycloudflare.com`

---

## 🔌 REST API

| Method | Endpoint                     | Who        | Description                         |
|--------|------------------------------|------------|-------------------------------------|
| POST   | `/api/auth/register`         | Public     | Create a Customer or Vendor account |
| POST   | `/api/auth/login`            | Public     | Log in, returns a token             |
| POST   | `/api/auth/logout`           | Logged in  | Log out                             |
| GET    | `/api/config`                | Logged in  | Current event settings              |
| PUT    | `/api/config`                | Admin      | Update settings (validated)         |
| POST   | `/api/simulation/start`      | Admin      | Open the sale                       |
| POST   | `/api/simulation/stop`       | Admin      | Stop all threads safely             |
| POST   | `/api/simulation/reset`      | Admin      | Clear the session                   |
| GET    | `/api/admin/users`           | Admin      | Registered users                    |
| POST   | `/api/vendor/release`        | Vendor     | Release one ticket into the pool    |
| GET    | `/api/vendor/my-tickets`     | Vendor     | My released / sold tickets          |
| POST   | `/api/customer/purchase`     | Customer   | Buy one ticket from the pool        |
| GET    | `/api/customer/my-tickets`   | Customer   | My tickets                          |
| GET    | `/api/simulation/status`     | Logged in  | Live counts                         |
| GET    | `/api/tickets/recent`        | Logged in  | Last 20 sold tickets                |

**WebSocket:** `ws://localhost:8080/ws` (STOMP), topics `/topic/status` and `/topic/logs`.

---

## 🔮 Possible improvements

- JWT tokens with Spring Security
- VIP customers with priority purchasing (`PriorityBlockingQueue`)
- PostgreSQL / MySQL instead of H2
- Always-on cloud hosting for the backend

---

## 👤 Author

**Maneesha Thathsarani** · [LinkedIn](https://www.linkedin.com/in/maneesha-thathsarani-362430340/) · [GitHub](https://github.com/PGMThathsarani)
