<div align="center">

# 🏦 Double Ledger Banking System

### Full-Stack Core Banking, Pure Double-Entry Accounting & Spring AI 2.0 Copilot

*Built for transaction correctness, concurrency safety, idempotent payments, strict RBAC, and zero-variance financial auditing.*

<p>
  <img src="https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-4.0.11-6DB33F?style=for-the-badge&logo=springboot&logoColor=white" alt="Spring Boot 4.0.11" />
  <img src="https://img.shields.io/badge/Spring%20AI-2.0.2-6DB33F?style=for-the-badge&logo=spring&logoColor=white" alt="Spring AI 2.0.2" />
  <img src="https://img.shields.io/badge/PostgreSQL-19.0-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" alt="PostgreSQL 19.0" />
  <img src="https://img.shields.io/badge/React-18-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React 18" />
  <img src="https://img.shields.io/badge/TypeScript-5-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
</p>

<p>
  <a href="https://ledgerlypay.vercel.app">
    <img src="https://img.shields.io/badge/Live%20Demo-ledgerlypay.vercel.app-265c47?style=for-the-badge" alt="Live Demo" />
  </a>
  <a href="PROJECT_REPORT.md">
    <img src="https://img.shields.io/badge/Full%20Engineering%20Report-Read-d4b886?style=for-the-badge" alt="Project Report" />
  </a>
  <img src="https://img.shields.io/badge/Tests-38%2F38%20Passing-15803d?style=for-the-badge" alt="Tests Passing" />
  <img src="https://img.shields.io/badge/Ledger%20Variance-%E2%82%B90.00-0f766e?style=for-the-badge" alt="Ledger Variance 0.00" />
</p>

</div>

---

## ✨ Why Double Ledger Stands Out

Most demo banking apps mutate a `balance` column directly (`balance = balance - amount`), which breaks under concurrent requests, retries, and partial failures.

**Double Ledger** enforces **100% pure double-entry accounting**:

```text
Transfer / Opening Deposit / Adjustment / Reversal
                       ↓
       Balanced Ledger Entries (DEBIT + CREDIT)
                       ↓
        Derived Balance = SUM(CREDIT) − SUM(DEBIT)
```

Every movement of money — including **opening deposits and admin adjustments** via **`SYSTEM_RESERVE_TREASURY`** — posts balanced `DEBIT` + `CREDIT` entries. Verified live against **Layerbase PostgreSQL `19.0`**:

| Integrity Metric | Verified Live Value |
| :--- | ---: |
| **Total Credits** | `₹5,67,70,80,915.00` |
| **Total Debits** | `₹5,67,70,80,915.00` |
| **Global Variance (`Credits − Debits`)** | **`₹0.00`** |
| **Balanced Status** | **✅ Yes** (`12` accounts checked) |

---

## 🖼️ Product Showcase (Light & Dark Glassmorphism)

Editorial **Emerald + Warm Ivory + Burnished Gold** (Light) and **Obsidian-Emerald Vault** (Dark) glassmorphic themes powered by `Newsreader`, `DM Sans`, and `IBM Plex Mono`.

| Admin Command Center (Light Glass) | Admin Command Center (Dark Vault) |
| :---: | :---: |
| ![Admin Light Glass](demo/screenshots/admin-light-glass.png) | ![Admin Dark Vault](demo/screenshots/admin-dark-vault.png) |

| Accounts Overview (Dark Vault) | AI Copilot — Live Balanced Verification |
| :---: | :---: |
| ![Accounts Dark Vault](demo/screenshots/accounts-dark-vault.png) | ![AI Copilot Balanced](demo/screenshots/ai-copilot-balanced.png) |

| Manager Operations Dashboard | Auditor Dashboard + AI Summary (`₹`) |
| :---: | :---: |
| ![Manager Dashboard](demo/screenshots/manager-dashboard.png) | ![Auditor AI Summary](demo/screenshots/auditor-ai-summary.png) |

| Customer Dashboard (`ROLE_USER`) | AI Copilot RBAC Isolation (`ROLE_USER`) |
| :---: | :---: |
| ![User Dashboard](demo/screenshots/user-dashboard.png) | ![AI Copilot RBAC](demo/screenshots/ai-copilot-rbac.png) |

---

## 🏗️ Architecture & Engineering Diagrams

### 1. System Architecture (Refactored v2.0)
<img width="100%" alt="Double-Ledger Architecture v2.0" src="demo/docs/architecture-v2.svg" />

### 2. Authentication & 5-Role RBAC (Refactored v2.0)
<img width="100%" alt="Double-Ledger Authentication & RBAC v2.0" src="demo/docs/auth-rbac-v2.svg" />

### 3. Transaction Processing
<img width="100%" alt="double-ledger-transaction-flow" src="https://github.com/user-attachments/assets/8fc646f1-12b2-4e77-af54-bd2ff051001a" />

### 4. Concurrency Control
<img width="100%" alt="double-ledger-concurrency-locking" src="https://github.com/user-attachments/assets/d7496283-3dbb-41ae-8569-6dedbc59905e" />

### 5. Idempotent Payments
<img width="100%" alt="double-ledger-idempotency-flow" src="https://github.com/user-attachments/assets/6e19c877-461e-4a1e-85bf-cb73c8c12fbf" />

### 6. Double-Entry Ledger
<img width="100%" alt="double-ledger-ledger" src="https://github.com/user-attachments/assets/ee199225-8e6a-4c5a-884f-0c31f28bfe94" />

### 7. Database Entity Relationship (ERD)
<img width="100%" alt="double-ledger-database-erd" src="https://github.com/user-attachments/assets/b2883957-e0bf-4eac-95c3-627c5b59f29f" />

### 8. Deployment Architecture (Refactored v2.0)
<img width="100%" alt="Double-Ledger Deployment v2.0" src="demo/docs/deployment-v2.svg" />

---

## 🤖 Spring AI 2.0 Features (Zero Schema Changes)

All AI capabilities sit behind an `AI_ENABLED` feature flag, stay **strictly read-only**, and mask identifiers before anything leaves the backend.

| Feature | Endpoint / Page | What It Does |
| :--- | :--- | :--- |
| **Banking AI Copilot** | `/ai-copilot` · `POST /api/ai/ask` | Role-scoped Q&A grounded exclusively in deterministic Java reads (`VERIFIED_LEDGER_CONTEXT`). Zero hallucinated numbers. |
| **Executive & User AI Summary** | `TransactionSummaryCard` (all dashboards) | Live credits, debits, net cashflow, inflow/outflow ratio bar, settlement health, and one-click `₹` AI summary. |
| **Natural-Language Search (`Smart Filter`)** | `POST /api/ai/parse-transaction-filter` | Parses queries like *"transfers above 15000 to priya"* into safe structured filters with regex fallback — **never raw SQL**. |
| **Masked CSV Export & AI Digest** | `/transactions` · `/my-transactions` | Downloads masked account statements (`XXXX-XXXX-1234`) alongside a concise `₹` monthly AI digest. |
| **Notification Center AI Alerts (`AI Scan`)** | `POST /api/ai/alerts/scan` | Reuses `NotificationService` (`SYSTEM_ALERT`) with state-aware daily deduplication for ledger variance, high-value transfers, exceptions, and KYC queues. |
| **Shared `FormattedAnswer` Renderer** | All AI surfaces | XSS-safe React renderer for headings, lists, **bold**, *italic*, inline `code`, and styled HTML `<table>` elements — zero raw Markdown. |

---

## ⚡ Core Banking Capabilities

- **Pure Double-Entry Engine:** Append-only `ledger` table paired with `SYSTEM_RESERVE_TREASURY` for balanced opening deposits and admin adjustments, plus `POST /api/ai/ledger/reconcile-opening` (`ROLE_ADMIN`-only, idempotent).
- **Concurrency & Idempotency:** Pessimistic row-level locking (`SELECT ... FOR UPDATE`) acquired in ascending account ID order to prevent deadlocks; persistent idempotency keys on UPI payments.
- **5-Role RBAC & Ownership Isolation:** `ROLE_ADMIN`, `ROLE_MANAGER`, `ROLE_CUSTOMER_MANAGER`, `ROLE_AUDITOR`, and `ROLE_USER` enforced across Spring Security, service boundaries (`OwnershipAuthorizationService`), and dynamic sidebar navigation.
- **Full Banking Suite:** Banks, KYC-gated customers, accounts, transfers, reversals, UPI & QR codes (`ZXing`), debit/credit cards & plans, loans & EMI schedules, CSV/PDF statements (`OpenPDF`), SSE card events, session management, rate limiting, and audit logs.

---

## 🧰 Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21 · Spring Boot `4.0.11` · Spring Security 7 · Hibernate `7.2.26` · Spring AI `2.0.2` · MapStruct · Lombok · `springdoc-openapi 3.3.0` |
| **Data** | PostgreSQL `19.0` (Layerbase) · H2 (isolated `test` & `h2` local demo profiles) · Redis/Caffeine caching |
| **Frontend** | React 18 · TypeScript · Vite · Tailwind CSS · shadcn/ui · TanStack Query · Recharts · React Hook Form · Zod |
| **Documents & Media** | OpenPDF (statements) · ZXing (UPI QR codes) · Framer Motion |
| **Testing** | JUnit 5 · Mockito · `38 / 38` passing offline against H2 |

---

## 🚀 Quick Start

### Option A — Instant Local Demo (H2 + Realistic Indian Banking Data)
No database setup required — boots with **3 banks, 4 staff roles, 5 customers (incl. Pending KYC), and balanced double-entry transfers**:

```powershell
# 1. Backend (port 8080, context path /api)
cd bank-backend
.\mvnw.cmd spring-boot:run "-DskipTests" "-Dspring-boot.run.useTestClasspath=true" "-Dspring-boot.run.profiles=h2"

# 2. Frontend (port 8081)
cd ..\bank-frontend
npm install
npm run dev
```

Open **`http://localhost:8081`**. *(Demo accounts: `admin` / `admin123`, `manager` / `manager123`, `custmgr` / `custmgr123`, `auditor` / `auditor123`, `aarav` / `password123`.)*

### Option B — PostgreSQL + Spring AI 2.0 Copilot

Set these environment variables (never commit secrets):

```powershell
$env:DB_URL = "jdbc:postgresql://<host>:5432/banking_system?sslmode=require"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "<your-db-password>"
$env:JWT_SECRET = "<base64-512-bit-secret>"

# Optional: Enable Spring AI 2.0 Copilot (OpenAI-compatible / Groq)
$env:AI_ENABLED = "true"
$env:AI_CHAT_MODEL_PROVIDER = "openai"
$env:OPENAI_BASE_URL = "https://api.groq.com/openai/v1"
$env:OPENAI_API_KEY = "<your-api-key>"
$env:CHAT_MODEL = "openai/gpt-oss-120b"
```

Run:
```powershell
cd bank-backend
.\mvnw.cmd spring-boot:run
```

### Build & Test
```powershell
# Backend tests (38/38 offline against H2)
cd bank-backend
.\mvnw.cmd test

# Frontend production build (0 console.* calls)
cd bank-frontend
npm run build
```

---

## 🔒 Security Guardrails

- **Read-Only AI:** Copilot can never execute transfers, modify balances, or approve loans.
- **No LLM-Driven SQL or IDOR:** Every AI tool resolves the caller from `OwnershipAuthorizationService.requireCurrentUser()` — never trusts user IDs from prompts.
- **PII Masking:** Account numbers, emails, and UPI IDs are masked via `BankingMaskingUtil` before leaving the JVM.
- **Clean Repo Hygiene:** `.env`, `.idea/`, `.vscode/`, `.ai/`, and build artifacts are excluded via `.gitignore`; `bank-frontend/src` contains **zero `console.*` calls**.
- **Auth Hardening:** Short-lived JWTs, hashed refresh-token rotation with reuse revocation, BCrypt password hashing, rate limiting on sensitive endpoints, and automated audit logging.

---

## 📁 Project Structure

```text
double-ledger-banking-system/
├── bank-backend/
│   ├── src/main/java/com/bank/
│   │   ├── ai/            # Spring AI 2.0 Copilot, Tools, Masking & AI Alert Service
│   │   ├── config/        # Web, CORS & profile-gated IndianDemoDataInitializer (h2)
│   │   ├── controller/    # 21 REST controllers
│   │   ├── entity/        # 20 JPA entities
│   │   ├── ledger/        # LedgerWriter & TreasuryAccountService (SYSTEM_RESERVE_TREASURY)
│   │   ├── repository/    # 20 Spring Data JPA repositories
│   │   ├── security/      # JWT, Refresh Tokens, Rate Limiter & SecurityConfig
│   │   └── service/       # Core banking, ownership authorization & notifications
│   ├── src/test/          # 38 JUnit 5 / Mockito tests (isolated H2 config)
│   └── pom.xml            # Spring Boot 4.0.11 + Spring AI 2.0.2 + OpenAPI 3.3.0
├── bank-frontend/
│   └── src/
│       ├── components/    # ai/FormattedAnswer, dashboard/TransactionSummaryCard,
│       │                  # transactions/SmartTransactionTools, NotificationCenter
│       ├── hooks/         # Resilient useDashboardData & domain hooks
│       ├── lib/           # API client, RBAC matrix & formatters
│       └── pages/         # 5 role dashboards, AiCopilotPage, Cards, Loans, UPI, Audit
├── demo/screenshots/      # Verified Light & Dark mode screenshots
├── PROJECT_REPORT.md      # Full architectural & engineering report
└── README.md
```

---

## 📄 License

Licensed under the **MIT License** — see [`LICENSE`](LICENSE).

<div align="center">
  <sub>Built with Java 21 · Spring Boot 4.0.11 · Spring AI 2.0.2 · PostgreSQL 19.0 · React 18</sub><br />
  <sub>Designed by <a href="https://github.com/aryandevcodes">@aryandevcodes</a></sub>
</div>
