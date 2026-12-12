# DECISIONS INDEX: RecoverIQ, v2.3 (12 Dec 2026)

Team **TheCodeCircuit** · PS01 Fintech · Quasar 5.0 · paste this into every architecture, design and build chat so no decision is silently reversed.
Full records for D28-D37 and D43 are in `docs/architecture/adr-log.md`.

**Status legend**
- **FROZEN**: stated in the submitted PPT or pitch video (inputs came from `ppt-handoff.md` v1.2). Do not change, including in the architecture step.
- **LOCKED**: decided in ideation or architecture. Change only through a change request logged in `CHANGELOG.md`.
- **STRETCH**: proposed and wanted on the agenda, but not committed. Build only if capacity allows.
- **OPEN**: still to be decided (section 5).

**Caveat:** FROZEN is derived from the handoff inputs, not from the submitted deck itself. Anything the deck says beyond this table is also frozen. Reconcile the two (see `STATUS.md`).

## 1. Product, scope and honesty

| ID | Decision | Status | Date |
|---|---|---|---|
| D1 | Ideation run in FAST mode | LOCKED | 8 Dec |
| D2 | Balanced ambition: a few Deep requirements, honest Simulated/Thin elsewhere | LOCKED | 8 Dec |
| D3 | Avoid: dashboard-only submission, chatbot wrapper, faked data | LOCKED | 8 Dec |
| D4 | Data is synthetic and labelled; no real PII | FROZEN | 8 Dec |
| D5 | Rule-based core is acceptable; AI must earn its place | LOCKED | 8 Dec |
| D6 | AI suggests, humans confirm, rules decide. The LLM never writes case state or touches money, rules or scores | FROZEN | 8 Dec |
| D7 | R16 is a reason mix and promise-kept rate with n shown, not "mood" | FROZEN | 8 Dec |
| D8 | Cash is never shown as Paid: collected → pending credit → Paid on lender credit (simulated) | FROZEN | 8 Dec |
| D9 | Compliance claims are limited to V (verified) items; our reading of rules is labelled U | FROZEN | 8 Dec |
| D10 | Rankings and numbers are computed from seeded synthetic events, never typed in | FROZEN | 8 Dec |
| D11 | Cut line (first to go): AI extraction + hardship flag → leaderboard → dashboard to 3 cards → offline to 2 event types → nudge simulator to a log table. Never cut: R1, R9, R14, basic offline, roles | LOCKED | 8 Dec |
| D12 | Scope cut on capacity: simulated gateway, 4 enforced rules, learning loop deferred, AI edge droppable | FROZEN | 8 Dec |
| D13 | Event hours are not relied on (~60% goes to mentor changes); feature freeze 10 Jan | LOCKED | 8 Dec |
| D14 | Build change-absorbing seams now: rules as data, adapter interfaces for gateway and channels, permission matrix as config, versioned scoring/default config, event-type registry | LOCKED | 8 Dec |
| D15 | The team divides the work; tables carry capability notes, not owners | LOCKED | 8 Dec |
| D16 | The PPT describes committed scope only; the rest is roadmap | FROZEN | 8 Dec |
| D18 | Locked scope: exactly-once core, offline-first PWA, cash-aware lifecycle, policy-as-code engine, hash-chained trail; AI note edge (merged hardship + voice-to-structure note); riders: complaint-adjusted leaderboard, reason-mix view, synthetic generator | FROZEN | 8 Dec |
| D19 | Tiers: **Deep** R1, R9, R14. **Thin** R4, R7, R11, R15, R16 (+ leaderboard, droppable). All other essentials Standard. **Deferred**: learning loop, retention job | FROZEN | 8 Dec |
| D24 | The 08:00-19:00 contact window is applied at every stage and channel (the rule text says "in default" and does not define it) | FROZEN | 8 Dec |
| D25 | The platform never sits in the funds flow; repayments go straight to the lender's account | FROZEN | 8 Dec |
| D27 | RBI coverage matrix as in `ppt-handoff.md` §1.5: 4 rules **enforced**, call time/count **logged**, the rest **deferred**, device locking **out of scope** | FROZEN | 8 Dec |

## 2. Technology (slide-2 decisions)

| ID | Decision | Status | Date |
|---|---|---|---|
| D17a | Case model: **full event sourcing**. The append-only log is the source of truth; case state, queue and dashboards are rebuilt from it | FROZEN | 8 Dec |
| D17b | Four enforced rules: contact window (with logged express-request override), frequency cap, grievance block on templates, do-not-contact flag | FROZEN | 8 Dec |
| D17c | AI note edge shown as planned and optional, droppable | FROZEN | 8 Dec |
| D17d | Payment gateway: simulated emulator with HMAC-signed webhooks behind an adapter, labelled **Simulated** | FROZEN | 8 Dec |
| D17e | Backend: **Java Spring Boot** REST API | FROZEN | 8 Dec |
| D17f | Database: **PostgreSQL** (append-only event table, unique constraints, projection tables) | FROZEN | 8 Dec |
| D17g | Frontend: **React + Vite PWA on Chrome** (Android), service worker + IndexedDB offline queue | FROZEN | 8 Dec |
| D17h | Speech-to-text: browser speech-to-text (Chrome) for Hindi/English with typed fallback; named generically on slides | FROZEN | 8 Dec |
| D17i | LLM: generic "LLM API"; provider not named | FROZEN | 8 Dec |
| D17j | Hash chain: **SHA-256 per case** over the event log | FROZEN | 8 Dec |
| D17k | Delivery and hosting: not mentioned on slides | FROZEN | 8 Dec |

## 3. Identity, schedule and process

| ID | Decision | Status | Date |
|---|---|---|---|
| D20 | Team name **TheCodeCircuit**; project title **Recover IQ**; PS01 Fintech | FROZEN | 8 Dec |
| D21 | Event date assumed 15 Jan 2027 (tentative) | LOCKED [A] | 8 Dec |
| D22 | Capacity ≈ 3 h per person per day to ~15 Jan; ~55% realisation; 1.5× estimate overrun; committed scope ≈ 126 estimate-hours. Milestones: M1 28 Dec (vertical slice + 90 s backup recording), M2 4 Jan, M3 9 Jan, freeze 10 Jan, hardening 11-14 Jan. Re-check M1 against the screening-pitch date, and re-check the 126 hours against the five spikes, the GharSe sprint and the chaos page | LOCKED [A] | 8 Dec |
| D23 | Demo device: Chrome on Android; languages Hindi and English | LOCKED | 8 Dec |
| D26 | PPT and pitch video submitted; their content is the frozen reference | FROZEN | 9 Dec |

## 4. Architecture decisions (from `docs/architecture/adr-log.md`)

| ID | Decision | Status | Date |
|---|---|---|---|
| D28 (ADR-001) | One Spring Boot app, one package per module, one Postgres. Packages under `com.recoveriq.backend`: platform, ledger, cases, payments, policy, promises, field, insights, demo | LOCKED | 10 Dec |
| D29 (ADR-002) | Summary tables are updated in the same transaction as the event, with a rebuild-from-log script | LOCKED | 10 Dec |
| D30 (ADR-003) | Reuse listed GharSe pieces after review; never its frontend, `PaymentService` or MySQL migrations. 3-hour sprint **passed 10 Dec (reported)** | LOCKED | 10 Dec |
| D31 (ADR-004) | Gradle (Kotlin DSL), Spring Boot 4.1.x (4.1.1), Java 17, PostgreSQL 18 in Docker, Flyway with timestamp-named migrations, GitHub Actions CI on every PR. `docker-compose.yml` and `.env` live in `backend/`. Deployment automation waits for S5 | LOCKED | 10 Dec |
| D32 (ADR-005) | One writer per case (row lock), server-side ordering, SHA-256 chain. Tamper-**evident**, never "tamper-proof" | LOCKED | 10 Dec |
| D33 (ADR-006) | Policy engine with block and record-and-flag modes, versioned config, injectable India-time clock. Frequency-cap value is config labelled "our default, not RBI-mandated" | LOCKED | 10 Dec |
| D34 (ADR-007) | AI behind a `NoteExtractor` adapter (Gemini, fake/cached, none), runs after sync, schema-validated suggestion events the agent confirms; a redaction step runs inside the adapter before any external call | LOCKED | 10 Dec |
| D35 (ADR-008) | Demo and chaos endpoints exist only behind a config flag, off by default | LOCKED | 10 Dec |
| D36 (ADR-009) | Borrower dispute link on the receipt (per-receipt token, small public page, `DISPUTE_RAISED` event). Not in the submitted PPT. Fallback: manager logs the dispute on the borrower's behalf | STRETCH | 10 Dec |
| D37 (ADR-010) | Money in integer paise everywhere | OPEN (proposed) | 10 Dec |
| D38 | Four roles exactly as the PS lists them: Agent, L2 Manager, L1 Manager, Executive. L1 is above L2. Permission matrix kept as config | LOCKED | 10 Dec |
| D39 | Scoring is a rule-based points system with reasons in versioned config. No ML. Weights are labelled "illustrative, not RBI". Channel threshold is config | LOCKED | 10 Dec |
| D40 | Cash trust model: cash never Paid, digital receipt, same-day-credit check flagged to the manager, UPI link or QR first. Residual risk is stated honestly in Q&A | LOCKED | 10 Dec |
| D41 | The GitHub repo is public. `backend/.env` stays gitignored, CI uses throwaway values only, and everything under `docs/` is publicly readable | LOCKED | 10 Dec |
| D42 (ADR-007) | Privacy posture for speech and the LLM: synthetic data only while on Gemini's unpaid tier (it may use content to improve Google products, and reviewers may read it); no real names, phone numbers or accounts in any note, test or demo; prefer on-device speech recognition if S1 shows it works for Hindi; production path is a paid or enterprise tier under a data processing agreement, or a local model, plus notice and consent | LOCKED | 10 Dec |
| D43 (ADR-011) | Staged hosting plan: everything local until M1 (28 Dec); then deploy the frontend only (S5b, about 1 hour); then trial one hosted backend and one hosted database around M2 (S5c, about 2 hours) and adopt the full-cloud setup only if they hold up. The local run and the 90-second recording are always the fallbacks. Avoid Amplify's own backend, database and auth, and anything that needs real money | LOCKED | 12 Dec |
| D44 | `Deployment_Playbook.md` is the source of truth for deployment: options, limits, sources, checklists and glossary. It is appended after each stage, starting after Stage 2 | LOCKED | 12 Dec |

## 5. OPEN: remaining items (not frozen)

| ID | To decide | Constraint from frozen items | Status (10 Dec) |
|---|---|---|---|
| O1 | Event schema, event-type registry, versioning, idempotency-key design (client event ID, gateway event ID) | D17a, D14 | PARTLY: pattern fixed (two unique keys, versioned event types); schema in system design |
| O2 | Hash-chain details: what is hashed, canonical form, genesis, verify API and tamper demo | D17j (per case) | PARTLY: approach fixed in D32; canonical form in system design; spike S4 pending |
| O3 | Projection strategy: in-transaction or async, rebuild process, read-model tables | D17a, D17f | RESOLVED: D29 |
| O4 | Offline sync protocol: ordering, batching, conflict handling, time handling, 4 event types | D17g, D11 | PARTLY: pattern fixed in blueprint AB-5; protocol in system design; spike S2 pending |
| O5 | Policy engine: rule format, evaluation points, override logging, "why blocked" payload | D17b, D14 | PARTLY: modes and clock fixed in D33; format in system design |
| O6 | Auth and sessions, the 4-role permission matrix, server-side masking | D14 | PARTLY: token holds user ID only, role read from the database, roles fixed in D38; matrix in system design |
| O7 | API contract style (OpenAPI), error envelope, versioning | D17e | PARTLY: OpenAPI plus the shared `ApiResponse`; stable error `code` added at contract freeze |
| O8 | Data model; money as integer paise (proposed) | D17f | OPEN: system design; paise is D37 |
| O9 | Scheduler for promise-to-pay and escalation jobs | D17e | RESOLVED: Spring `@Scheduled` inside the app, jobs safe to run twice (blueprint AB-5) |
| O10 | Gateway emulator and chaos page design (replay, tamper buttons) | D17d | PARTLY: design in D35 and blueprint AB-8; spec in system design |
| O11 | Hosting, CI and deployment (not named on slides) | D17k | PARTLY: CI resolved in D31; hosting follows the staged plan in D43 (local until M1, S5b frontend deployment, S5c hosted backend and database trial around M2). The full-cloud setup is decided only after S5c |
| O12 | LLM provider, speech-to-text approach, structured-output schema, caching and fallback | D17c, D17h, D17i, D6 | PARTLY: Gemini behind an adapter (D34, D42); speech approach (default vs on-device), redaction rules and schema pending spike S1 |
| O13 | GharSe boilerplate reuse: time-box 2-3 h and read first | D17e | RESOLVED: D30, sprint passed |
| O14 | Repo layout, test strategy, smoke script | none | RESOLVED: layout in blueprint AB-8, JUnit tests against real Postgres, `scripts/smoke.sh` exists and passes |
| O15 | Synthetic generator and seed design | D4, D10, D18 | OPEN: system design |
| O16 | Judging weights [?], exact screening-pitch date [?], full member names [?], whether the event requires or rewards a public demo URL [?] (ask the PS01 coordinator) | none | OPEN. Team leader: Sanskar |
| O17 | Module ownership map (blueprint AB-4) | D15 | OPEN: team fills before system design |