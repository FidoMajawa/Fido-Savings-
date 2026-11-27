# Fido Savings — ASP.NET Core Web API Documentation

Base URL (Local Emulator): `http://10.0.2.2:5080/`  
Currency: **Malawian Kwacha (`MWK`)** (`decimal(18,2)`)  
Authentication: **JWT Bearer Token** (`Authorization: Bearer <token>`)

## 1. Authentication

| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public | Register a Malawi phone (`+265...`) and hashed password (PBKDF2). |
| `POST` | `/api/auth/login` | Public | Authenticate with phone number & password; returns JWT & user profile. |
| `POST` | `/api/auth/verify-otp` | Public | Confirm 6-digit OTP verification code. |
| `POST` | `/api/auth/reset-password` | Public | Reset password using verified OTP code. |

## 2. Groups & Membership

| Method | Endpoint | Roles | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/groups` | Authenticated | List savings groups the user belongs to. |
| `POST` | `/api/groups` | Authenticated | Create a new group, generate unique `FIDO-XXX-XXXX` code, assign creator leadership. |
| `POST` | `/api/groups/join` | Authenticated | Join an existing group using an invitation code. |

## 3. Contributions & Savings

| Method | Endpoint | Roles | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/contributions` | `Treasurer`, `Admin` | Record a member deposit with `clientTransactionId` idempotency guard. |

## 4. Loans & Repayments

| Method | Endpoint | Roles | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/loans/applications` | Active Member | Submit a loan request (`requestedAmount`, `durationMonths`, `purpose`). |
| `POST` | `/api/loans/applications/{id}/review` | `Chairperson`, `Admin` | Approve or reject loan request; calculates `totalPayable` and writes `AuditLogs`. |
| `POST` | `/api/loans/repayments` | `Treasurer`, `Admin` | Record repayment installment and decrement `outstandingBalance`. |

## 5. Offline-First Synchronisation

| Method | Endpoint | Auth | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/sync/push` | Authenticated | Batch-push queued offline mutations (`APPLIED`, `DUPLICATE_IGNORED`, `CONFLICT`, `REJECTED`). |
