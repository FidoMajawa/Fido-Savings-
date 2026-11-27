# Fido Savings — Malawi Community Savings & VSLA Platform

Fido Savings is an offline-first Android application (Kotlin + Jetpack Compose + Material 3 + Room + Retrofit + DataStore) paired with an ASP.NET Core 8 Web API and normalized PostgreSQL database designed for Malawian community savings groups, VSLAs, church groups, youth groups, and cooperatives (`MWK`).

## Repository Structure

- `/app/` — Complete Android Studio project (`com.aistudio.fidosavings.mwkapp`)
- `/backend/database/schema.sql` — Normalized PostgreSQL DDL (`NUMERIC(18,2)` monetary columns, UUID keys, `client_transaction_id` deduplication)
- `/backend/FidoSavings.Api/` — ASP.NET Core 8 Web API with Entity Framework Core, JWT Authentication, PBKDF2 password hashing, group-level RBAC, and `/api/sync/push`
- `/backend/API_DOCS.md` — Endpoint reference

## Running the Android App

1. Open the root project in Android Studio or build with Gradle (`gradle :app:assembleDebug`).
2. On the Sign In screen, either register a new Malawian phone number (`0999...` / `0888...`) or tap **Load Malawi VSLA Demo Workspace** to explore *Area 25 Unity VSLA* immediately offline.
3. Configure your backend server URL anytime under **Profile → Offline Sync & Backend API**.

## Running the ASP.NET Core + PostgreSQL Backend

1. Create a PostgreSQL database `fido_savings` and run `/backend/database/schema.sql`.
2. Export environment variables:
   ```bash
   export POSTGRES_PASSWORD="your-strong-db-password"
   export JWT_SIGNING_KEY="your-32-plus-character-signing-key"
   ```
3. Run the API:
   ```bash
   cd backend/FidoSavings.Api
   dotnet restore
   dotnet run --urls http://0.0.0.0:5080
   ```
4. Point the Android app's **Backend API Base URL** to `http://10.0.2.2:5080/` (Android emulator) or your deployed HTTPS endpoint.
