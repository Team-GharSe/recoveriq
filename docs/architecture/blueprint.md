# ARCHITECTURE BLUEPRINT: RecoverIQ, v1.4 (12 Dec 2026)

Team **TheCodeCircuit** · PS01 Fintech · Quasar 5.0 · Mode: Hackathon · Speed: Fast
Save as `docs/architecture/blueprint.md`. Companion files: `adr-log.md` (decisions), `spikes.md` (experiments), `Deployment_Playbook.md` (deployment source of truth).
Labels: **V** verified · **U** unverified · **A** assumption · **[?]** open.

---

## AB-0 Control

| | |
|---|---|
| Version | v1.4, 12 Dec 2026 (v1.3 plus the locked staged hosting plan and the Deployment Playbook) |
| Inputs used | Idea Lock Sheet v2, `02-decisions.md` v1 (frozen items are not changed here), `00-brief.md` v1, the PS essentials, domain notes, RBI checklist, Future Scope, Developer Playbook, GharSe backend code (auth, errors, payments, config) and its `build.gradle.kts` |
| Not seen | `ppt-handoff.md` and `ideation-log.md`. `STATUS.md` (9 Dec) was read on 10 Dec. The submitted deck has not yet been reconciled against `02-decisions.md`. If the deck contradicts it, the deck wins and this file needs a change request |
| Status | Architecture complete. GharSe reuse sprint **passed** and spike S3 **passed** (10 Dec, reported by Meet; outputs not independently checked). Spikes S1, S2, S4, S5 pending. Owners not yet assigned. Repo is public on GitHub, CI set up (first run result not yet recorded) |
| Change log | v1.0 (10 Dec): first version. v1.1 (10 Dec): sprint and S3 results recorded (AB-7, AB-9), CI and public-repo notes (AB-8), open items and fitness report updated (AB-12). v1.2 (10 Dec): privacy posture added (AB-2, AB-5, AB-6, AB-7), spike S1 extended, open items updated (AB-12). v1.3 (11 Dec): hosting options researched, spike S5b added (AB-6, AB-9, AB-12). v1.4 (12 Dec): staged hosting plan locked (D43, ADR-011), spike S5c added, Deployment Playbook created (AB-6, AB-8, AB-9, AB-11, AB-12) |
| Next step | Team reads this file, `adr-log.md` and `spikes.md`, fills the ownership map (AB-4), then system design starts |

**How to read this with your team.** Read the glossary below, then AB-4 (modules and ownership) and AB-5 (patterns). AB-1 to AB-3 explain why the shape is what it is.

### Plain-language glossary

| Term | Meaning here |
|---|---|
| **Case** | One overdue account. Exactly one case per account |
| **Event / event log** | Every change to a case (payment, promise, visit, note) is added as a new row in an insert-only table. We never edit or delete rows. Current state is worked out from the log. Also called *event sourcing* |
| **Summary table** | A normal table with one row per case (status, score, agent...), updated in the same database transaction as each event so screens load fast. If it is ever wrong, we delete it and rebuild it from the log. It is not a second source of truth. Also called a *projection* |
| **Idempotent** | Doing the same thing twice has the same effect as doing it once. This is how a duplicate payment callback or a replayed offline action does no harm |
| **Webhook / callback** | The payment gateway's server calling ours to say "this payment succeeded" |
| **Hash chain** | Each event stores a SHA-256 fingerprint that includes the previous event's fingerprint. Edit an old row and the fingerprints stop matching at exactly that row. It shows tampering, it does not prevent it |
| **Policy engine** | One place that decides whether a contact (nudge, visit, call) is allowed, using rules kept as versioned config, and explains why |
| **Adapter** | An interface in front of anything external (gateway, SMS, LLM), so a simulated version can replace it |
| **Simulated** | A stand-in we built, always labelled as such in the UI |
| **Spike** | A short, time-boxed experiment with a pass/fail rule, run before we commit to a decision |
| **CORS** | The browser asks the server "may a page from this origin read your answers?". The server answers with a guest list of allowed origins. Enforced by the browser, configured on the server |
| **Flyway migration** | A numbered SQL file that changes the database. Runs once, in order, at app start. Never edit one that has already run |
| **CI** | GitHub runs our build and tests on a clean machine for every pull request |

---

## AB-1 Drivers

### Constraints (fixed)
- Feature freeze 10 Jan 2027, event about 15 Jan **[A]**. Committed scope about 126 estimate-hours **[A]**. Milestone M1 on 28 Dec.
- Zero budget. No sponsor APIs or datasets. All data synthetic and labelled.
- Frozen stack (D17a-j): Java Spring Boot, PostgreSQL, React + Vite PWA on Android Chrome, full event sourcing, SHA-256 chain per case, simulated gateway with signed callbacks, Hindi and English.
- PS rules: a case is never shown Paid or closed before confirmation. No fabricated rankings. Four roles with masked customer data.
- Mentors will request changes during the event, so change must be cheap (D13, D14).

### Top 5 qualities that decide the design

| ★ | Quality | Test scenario | Pass looks like |
|---|---|---|---|
| 1 | **Money is correct** | The same payment callback arrives twice, or 100 times, or cash is recorded | Exactly 1 posting. Never Paid without a verified callback or lender credit |
| 2 | **Offline works** | Agent does check-in, collection, note and promise with no signal, the app is killed mid-sync, then signal returns | 0 duplicates, 0 lost, and the app shows its sync state |
| 3 | **One truth** | Agent, manager and executive open the same case. Separately, someone edits one stored row | All views agree. Verification fails at exactly the edited event |
| 4 | **Rules are enforced and explainable** | A nudge is scheduled for 19:05 | Blocked, and the answer shows rule, RBI paragraph and policy version. Changing the window is a config change |
| 5 | **Easy to change** | A mentor asks for a new rule, role view, report or channel | Config change or new module, deployed in 10 minutes. A typical change takes at most 2 hours. Old events still load |

Also matters, with no dedicated mechanism: testing (replaceable clock, replayable seed data), security (role looked up on the server, never trusted from the token), demo safety (cold start, venue network, 90-second recording), growth (tenant, portfolio and region IDs on every event).

---

## AB-2 Context and boundaries

```mermaid
flowchart LR
  Agent["Field agent<br/>Android Chrome app"]
  Mgr["Managers and executive<br/>browser"]
  Ops["Collections ops<br/>CSV upload"]
  subgraph RIQ["RecoverIQ"]
    PWA["React + Vite PWA<br/>offline queue on the phone"]
    API["Spring Boot server<br/>rules, summaries, scheduled jobs"]
    DB[("PostgreSQL<br/>event log + summary tables")]
    GW["Fake payment gateway<br/>SIMULATED, signed callbacks"]
    CH["Fake SMS/WhatsApp sender<br/>SIMULATED"]
    CHAOS["Chaos page<br/>replay and tamper buttons"]
  end
  STT["Chrome speech-to-text<br/>needs internet (U)"]
  LLM["LLM API<br/>optional, suggestions only"]
  LMS["Lender system<br/>CSV in, credit event SIMULATED"]
  Agent --> PWA
  Mgr --> PWA
  Ops --> PWA
  PWA <--> API
  API --> DB
  PWA -.-> STT
  API -.-> LLM
  API --> GW
  GW -->|"signed callback"| API
  API --> CH
  LMS --> API
  CHAOS --> API
```

### Who is the source of truth

| Fact | We trust | We never trust |
|---|---|---|
| Paid | The gateway's signed callback, with a unique event ID | The app, the agent, the manager |
| Cash reached the lender | The lender credit event (simulated) | The agent saying "collected" |
| When something happened | The server's receive time (India time) | The phone's clock (kept only as "claimed time") |
| Where the agent was | GPS at check-in, labelled a verification aid | GPS as proof (it can be faked) |
| Who can see what | A server-side role lookup on every request | The role inside the login token |
| Whether a rule allows something | The server's policy engine | Any check done in the app |
| AI and speech output | A suggestion. Checked against a fixed schema, and a human confirms. Borrower text can try to trick the AI, so output is limited to fixed options and dates and can never touch case state, money, rules or scores | Anything it says |
| CSV rows | Validated. The unique account key stops duplicates | The file |

### Real vs simulated

| Really built | Simulated (labelled in the UI) | Third party, availability U |
|---|---|---|
| Intake, scoring rules, state machine, policy engine, hash chain, signature checking (real crypto, fake sender), offline queue, masking, GPS | Payment gateway, SMS/WhatsApp/email, lender credit event, lender feed | Chrome speech-to-text, free LLM tier, free hosting and Postgres |

### Data sensitivity
- **Personal:** borrower identity, contact details and free-text notes (notes may mention hardship, so mask by role).
- **Financial:** amounts and payment events.
- **Agent data:** GPS and activity.
- **Goes to a vendor:** audio (speech recognition) and note text (LLM). Data is synthetic, and a redaction step is designed in. See the privacy posture below.

### Privacy posture (added 10 Dec 2026)

Two hops can send personal data to a third party:

| Hop | What leaves the device | Demo (synthetic data) | Production path |
|---|---|---|---|
| Speech to text (Chrome) | Audio. In the default mode Chrome's speech recognition sends audio to a server. In on-device mode (`processLocally = true`) neither audio nor transcript leaves the phone. Hindi on-device support on the demo phone is U (spike S1) | Either mode, with synthetic speech only | On-device mode only |
| Text to LLM (Gemini) | The redacted note text. On the unpaid tier Google may use content to improve its products and human reviewers may read it. On the paid tier it is not used for that, but is logged for a limited time to detect misuse (terms of Oct 2025 read on 10 Dec; check the live page, U) | Unpaid tier is acceptable for synthetic text only | Paid or enterprise tier under a data processing agreement, or a local model in India, plus notice and consent |
| Agent GPS and activity | Stays in our database. Agent data is personal data of the agent (domain notes, risk 6) | Synthetic agents | Retention and access rules in system design |

Rules:
1. Synthetic data only while on the unpaid tier. No real names, phone numbers or accounts in any note, test or demo.
2. Redaction runs inside the adapter before any external call: strip names, phone numbers, account numbers and addresses, and never send the case ID or borrower identity.
3. Prefer on-device speech when S1 shows it works for Hindi.
4. The provider is swappable through the adapter.
5. The AI only suggests, and a human confirms (D6).

Legal note (U, get counsel): a borrower's voice and notes are personal data under the DPDP Act. Main duties start about 13 May 2027 (18 months after 13 Nov 2025, our arithmetic). The DPDP Rules were not read. Voice-distress detection from audio stays out of scope (see Future Scope).

**Q&A line:** "Demo data is synthetic. We redact before the AI sees anything, the AI only suggests and a human confirms, and in production this runs on-device or on a paid tier under a data processing agreement."

---

## AB-3 Style

| Criterion (weight) | A: One Spring Boot app, modules inside | B: App + separate worker process | C: Small services |
|---|---|---|---|
| Meets top 5 qualities (25) | 4 | 4 | 4 |
| Team skill fit and reuse (20) | 5 | 4 | 2 |
| Time to first demo (20) | 5 | 4 | 1 |
| Easy to debug (10) | 5 | 4 | 2 |
| Free-tier cost (10) | 5 | 4 | 1 |
| Growth path (10) | 3 | 4 | 5 |
| Risk and unknowns (5) | 4 | 3 | 1 |
| **Total /100** | **90** | **79** | **49** |

Sensitivity: if time-to-demo drops to 5 and growth rises to 25, A still wins, 84 to 79. Decision: **ADR-001** (one app, many modules, one Postgres). Reversal cost: two-way door.

### Known tensions and how we handle them

| # | Tension | Handling |
|---|---|---|
| C1 | **Event sourcing is frozen** but is normally a hackathon risk: event shapes will change when mentors change rules, and summary tables can drift from the log | Keep it small: one Postgres table, one stream per case, summary tables updated in the same transaction, no broker, no framework. Rebuild = a replay script. Version number on every event type from day one (ADR-002, ADR-005) |
| C2 | **Demo step 3 (airplane mode + spoken Hindi + AI)**. Chrome speech-to-text usually sends audio to Google's servers (U), and the LLM needs internet | Spike S1. Fallback: note typed or dictated offline, queued as text, AI suggestion after sync, agent confirms. Slides name speech generically, so this is safe |
| C3 | **Hash chain vs two writers on one case** (payment callback and offline sync at once) | Order by the server's receive sequence under a per-case row lock. Phone time is stored as "claimed time". The chain is tamper-**evident** only. Never say "tamper-proof" in Q&A (ADR-005) |
| C4 | **08:00-19:00 also covers visits**, but an offline visit is reported after it happened | Two modes: **block** (nudges, scheduling) and **record-and-flag** (late-reported actions). Clock fixed to India time and replaceable, so "19:05" can be demoed at any hour. A demo clock must show a visible banner (ADR-006) |
| C5 | **Spring Boot on free hosting**: memory, cold start, sleeping apps | Spike S5. Fallback: laptop-hosted demo, with `adb reverse` or same Wi-Fi to reach the phone (U) |
| C6 | **The message-frequency limit has no number in the RBI text** (100Z says "excess") | The limit is policy config, labelled "our default, not RBI-mandated" |

---

## AB-4 Building blocks

### Capability map

| Requirement | Module |
|---|---|
| R1 intake, R2 scoring, R3 channel, R4 allocation, R15 default | M3 Case Management |
| R5 agent app | Client, using M3's worklist API |
| R6 GPS, R12 offline (server half), R17 notes | M7 Field and Notes, plus Client |
| R7 nudges | M5 Policy and Nudges |
| R8 collection, R9 confirmation | M4 Payments |
| R10 promises and escalation | M6 Promises and Disputes |
| R11 dashboards, R16 city/state, leaderboard | M8 Insights |
| R13 permissions | M1 Platform |
| R14 audit and compliance | M2 Case Ledger (chain) and M5 (rules) |

Every requirement has a module, and every module serves a requirement.

### Module table and ownership map

Java package root: `com.recoveriq.backend`. Dependencies point downward only: no cycles, and modules never touch each other's tables. **Owner and Backup are for the team to fill in before system design.** "Backup" is someone who can debug that module at 3 a.m. Sanskar reviews every PR.

| ID | Module (package) | What it does | Owns data | Exposes (high level) | Depends on | Skills needed | Owner | Backup |
|---|---|---|---|---|---|---|---|---|
| M1 | **Platform** (`platform`) | Login, roles and permission matrix, server-side masking, error format, config, replaceable India-time clock | `app_user`, permission matrix | Login and "who am I", role checks, masking helpers, `Clock` | none | Backend auth. Mostly reuse from GharSe | | |
| M2 | **Case Ledger** (`ledger`) | Event table, appending events, duplicate keys, per-case row lock, hash chain, verify, rebuild of summary tables | `case_event` | `append(case, event)`, `verify(case)`, `rebuildSummaries()` | M1 | **Deepest backend:** database transactions, locking, hashing | | |
| M3 | **Case Management** (`cases`) | CSV intake, scoring with reasons, channel decision, default flag, allocation and reassignment | `case_summary`, `agent_load`, scoring config | CSV upload, ranked worklist, reassign, score explanation | M1, M2 | Backend rules and CSV. Scoring config and default flag are junior-friendly with a spec | | |
| M4 | **Payments** (`payments`) | Payment link, UPI/cash capture, receipt, signed webhook, cash lifecycle, gateway emulator | `payment_attempt` | Collect, receipt, webhook endpoint, lender-credit event, status check | M1, M2 | Backend: webhooks, signatures, state machines. Reuse the GharSe pattern | | |
| M5 | **Policy and Nudges** (`policy`) | Four enforced rules, "why blocked?", nudge simulator | `contact_log`, policy versions | `check(contact)` returning allow / block / flag plus reason, nudge send | M1, M2 | Backend rules engine and one simple UI page | | |
| M6 | **Promises and Disputes** (`promises`) | Promise tracking, broken-promise job, escalation, dispute routing | `promise` | Create promise, status, escalation queue, dispute queue | M1, M2 | Backend scheduled jobs | | |
| M7 | **Field and Notes** (`field`) | Offline sync endpoint, check-in, notes, AI suggestion adapter | none (uses M2) | Batch `/sync`, check-in, note and suggestion | M1, M2, M5 | Backend API, AI prompt and schema. The AI part is droppable | | |
| M8 | **Insights** (`insights`) | Dashboards, city/state reason mix, leaderboard | none (read-only queries over summaries) | Dashboard cards, R16 table, leaderboard | M1 | SQL and charts. The R16 table is junior-friendly | | |
| C | **React PWA** (`frontend/`) | Agent area (offline queue, GPS) and manager/executive area | none | Calls the API only | API | Frontend: PWA, service worker, IndexedDB. **Riskiest piece** | | |
| D | **Demo and chaos** (`demo`) | Replay, tamper, clock and lender-credit buttons | none | Flag-gated endpoints | M2, M4, M5 | Backend plus one page | | |

Support work (not modules): synthetic data generator, `smoke.sh`, fixtures. The generator and smoke script are junior-friendly with a spec.

```mermaid
flowchart TD
  Client["React PWA<br/>agent area + manager area"] --> API["REST API"]
  API --> M3["M3 Case Management"]
  API --> M4["M4 Payments"]
  API --> M5["M5 Policy + Nudges"]
  API --> M6["M6 Promises + Disputes"]
  API --> M7["M7 Field + Notes"]
  API --> M8["M8 Insights"]
  M3 --> M2["M2 Case Ledger"]
  M4 --> M2
  M5 --> M2
  M6 --> M2
  M7 --> M2
  M7 --> M5
  M2 --> M1["M1 Platform"]
  M8 -.reads only.-> DB[("Postgres")]
  M2 --> DB
  M4 --> GW["Gateway emulator (adapter)"]
  M5 --> CH["Nudge simulator (adapter)"]
  M7 -.-> LLM["LLM adapter"]
```

### Roles (four, exactly as the PS lists them; L1 is above L2)

Permissions below are a proposal. The final matrix is defined in system design (O6) and kept as config.

| Role | Sees | Can do |
|---|---|---|
| Agent | Only their own cases, with limited customer details | Work the worklist, check in, collect, record notes and promises |
| L2 Manager | Their team's cases and agents | Reassign, handle escalations and disputes, watch team activity |
| L1 Manager | Several teams or the whole branch | Everything L2 does across teams, plus trail verification |
| Executive | Mostly totals and trends, masked borrower data | Read-only dashboards |

### Data architecture

| Concept | Source of truth | Derived |
|---|---|---|
| Everything that happened to a case | `case_event` (insert-only) | everything else |
| Current case status, score, agent | none (derived) | `case_summary` |
| Money state | events, with a unique gateway event ID | `payment_attempt` |
| Contact history | events | `contact_log` (used for message limits) |

- `case_event` columns: case ID, sequence number, event type and version, payload, previous hash and hash, server receive time, claimed (phone) time, actor, policy version, client event ID (unique), gateway event ID (unique), tenant, portfolio and region IDs (a single value in the demo).
- Consistency: strong for events, summaries and money, all in one transaction. Eventual only for AI suggestions (after sync) and nudge sending (after commit).

---

## AB-5 Patterns (how we solve each recurring problem)

| Concern | What we do | Why |
|---|---|---|
| **Login and roles** | Token holds only the user ID. The role is looked up in the database on every request (GharSe's `JwtAuthFilter` already does this). Staff accounts are seeded, with no public sign-up. Roles and permissions live in config. Each role gets its own response shape, so masking happens on the server | A client cannot promote itself. Mentors may ask for a new role view |
| **Audit trail** | Every state change is an insert into `case_event`. The same transaction updates `case_summary`. Before writing, lock that case's row (`SELECT ... FOR UPDATE`) so a case has one writer at a time and a clean order. Hash = SHA-256 over (previous hash, sequence, type, version, payload, server time, actor). First event of a case uses a fixed starting value | One order is what makes the chain checkable. Details in system design (O2) |
| **Duplicate protection** | Two unique keys on events: `client_event_id` (made by the phone) and `gateway_event_id`. A duplicate hits the unique constraint and returns the original result instead of an error | The database enforces "exactly once", not our code's memory |
| **Payment callbacks** | Verify the signature on the raw bytes. Insert the event. If the key exists, return 200 and do nothing. Genuine temporary failure returns 5xx so the gateway retries. Amount mismatches and unreadable-but-signed callbacks are **recorded as events**, not only logged. A status endpoint and a "recheck" button cover a callback that never arrives | Closes two gaps in GharSe, where those cases only reached the log file |
| **Offline sync** | Each action is saved on the phone with its own UUID and claimed time. When online, the app sends a batch. The server answers per event: applied, duplicate, or rejected with reason. The phone deletes only acknowledged events and always shows sync state. Four event types: check-in, collect, note, promise. Sync on app open and on the browser's "online" event | A killed app or flaky signal cannot lose or double an action. Background sync is unreliable (U) |
| **Rules as config** | A versioned policy table holds window start and end, message limits, grievance text, do-not-contact. Every decision stores the policy version. Two modes: block and record-and-flag. One injectable clock fixed to India time | Mentor changes become config edits. "19:05" is demoable at any hour |
| **AI notes** | `NoteExtractor` interface with implementations: Gemini, a fake/cached one for demos, and "none". Runs after sync, never during it. Reply must fit a fixed schema (enum reason codes, a date, an amount, two yes/no flags), otherwise it is discarded. A redaction step inside the adapter strips names, phone numbers, account numbers and addresses before any external call. Saved as a *suggestion* event. The agent's confirmation is a separate event | The AI can fail or be tricked without touching case state, and personal details stay out of the vendor call |
| **Scheduled jobs** | Spring `@Scheduled` inside the same app: broken-promise check, "cash collected but not credited by end of day". Each job is safe to run twice and uses the injectable clock | No extra process to host or debug |
| **API conventions** | Reuse GharSe's `ApiResponse` shape. camelCase JSON, UTC ISO-8601 timestamps, money in integer paise (ADR-010, to confirm). OpenAPI frozen at contract freeze. A stable error `code` field is added at contract freeze | The contract protects against frontend/backend drift |
| **CORS** | Allowed origins come from config (`app.cors.allowed-origins`), not code. Phone testing from the laptop's Wi-Fi address needs that origin on the list too | GharSe hard-coded port 5500 |
| **Debugging at 3 a.m.** | A request ID in every log line, the health endpoint, a "last 50 events" panel on the chaos page | Fast diagnosis during a live demo |
| **Security basics** | Secrets only from environment variables, `.env` gitignored, `.env.example` committed. CSV rows validated. Safe default profile: dev-only settings live in `application-dev.yml`, activated by `bootRun` | Fixes GharSe's default `dev` profile |

### How scores are decided (R2, R3)

A points system, **no ML**. RBI only gives the overdue bands (up to 30 days, 31-60, 61-90, NPA after 90; V from the 2021 circular). The weights and thresholds are our own and are labelled "illustrative, not RBI". ML is not necessary (the PS accepts rule-based) and not honestly feasible (no real repayment history, and a model trained on data we generated would only relearn our own rules). The learning loop is deferred.

Illustrative `scoring-v1` (kept in versioned config):

| Rule | Points |
|---|---|
| 45 days overdue (31-60 band) | +25 |
| 3 missed EMIs | +15 |
| 1 broken promise | +10 |
| Overdue amount ₹15,000 or more | +10 |
| **Total** | **60** |

Stored result: `score 60, reasons [DPD_31_60:+25, MISSED_EMI_3:+15, BROKEN_PTP_1:+10, AMOUNT_15K+:+10], version scoring-v1`. With a channel threshold of 50, this case goes to a field agent. A case with 8 days overdue, 1 missed EMI and ₹3,000 scores 15 and goes to digital nudges. The queue is sorted by score. Scoring uses repayment behaviour only, never personal traits. The PS's "no fabricated rankings" applies to the agent leaderboard, which is computed from real events.

### Cash trust model

For cash there is no gateway callback, so the first report comes from the agent. We cannot remove that trust, but we limit and expose it:
1. Cash is never Paid. It goes collected → pending credit → Paid only on lender credit (D8).
2. The borrower receives a digital receipt showing the amount.
3. Cash recovery must be credited the same day (V: Digital Lending 9(v)). Collected-but-not-credited cash is flagged to the manager at end of day, and per-agent collected vs credited is compared.
4. Time and GPS on the collection event, with the hash chain preventing silent edits.
5. UPI link or QR is pushed first, because the money goes straight to the lender and the gateway proves it.

**Honest limit for Q&A:** if an agent records ₹4,000 while the borrower really paid ₹5,000 and the borrower never checks the receipt, we cannot detect it. We make discrepancies visible and traceable, but we do not prevent them. The optional borrower dispute link (ADR-009, stretch) adds a path for later discovery.

---

## AB-6 Stack

| Layer | Choice | Version status | Rejected |
|---|---|---|---|
| Backend | Java + Spring Boot (frozen). Gradle (Kotlin DSL) | **Spring Boot 4.1.1, Java 17 toolchain, jjwt 0.12.6: V**, from GharSe's `build.gradle.kts`. A 4.1.2 patch exists (spring.io, 23 Oct 2026). 4.2 was in release candidate on that date and an article from December describes it as out; exact 4.2.x not confirmed. Do not upgrade mid-project | Python alongside it (two languages) |
| Database | PostgreSQL (frozen), run locally in Docker | **18 V**. PostgreSQL's site lists 19 as released on 19 Nov 2026, but one major behind is the safer match for managed free tiers (host support U). Fallback `postgres:17` locally if Flyway reports "Unsupported Database" | MySQL, SQLite |
| Migrations | Flyway, timestamp-named SQL files | Postgres needs `flyway-database-postgresql` if Initializr did not add it (U) | Hibernate auto-DDL |
| Frontend | React + Vite PWA (frozen) | Vite docs list 8.1 as the current line. Check the required Node version at scaffold time. React, IndexedDB wrapper and PWA plugin: pin at scaffold, commit the lockfile | Native app, Flutter |
| Offline storage | IndexedDB through a small wrapper | pick and verify at scaffold | localStorage |
| Login | Spring Security + JWT + BCrypt (reuse) | same as GharSe | custom auth |
| LLM | Gemini behind `NoteExtractor`, model name in env | free-tier limits U. The unpaid tier may use content to improve Google products (terms of Oct 2025, check the live page), so synthetic data only | local model only if the Hindi test passes |
| Speech | Chrome Web Speech (frozen) | spike S1: test the default (server) mode and the on-device `processLocally` mode | paid speech APIs |
| Tests | JUnit + Spring Boot tests against real Postgres (Docker), plus `smoke.sh` | | H2 in-memory (behaves differently) |
| CI | GitHub Actions: build and test on every PR (see AB-8) | action versions checked on 10 Dec | none |
| Hosting | **Staged plan, locked (D43, ADR-011):** local until M1; then a frontend-only deployment (S5b); then a hosted backend and database trial around M2 (S5c). The full-cloud setup (Option 3) is decided only after S5c. Details in `Deployment_Playbook.md` | free-tier limits U | laptop is the fallback. Amplify's own database and auth are not used |

**Local setup facts:** WSL Ubuntu with VS Code opened from WSL. JDK 17 installed in WSL. Postgres in Docker. `docker-compose.yml` and `.env` live in `backend/` (Spring resolves `.env` relative to where the app starts). Run the app with `./gradlew bootRun`. Dev-only settings (`show-sql`, Flyway out-of-order) are in `application-dev.yml` and activated by `bootRun`. Lombok and the mail starter are dropped from the new project.

### Hosting options (researched 11 Dec 2026, plan locked 12 Dec 2026)

Full detail, current limits and sources are in `Deployment_Playbook.md`, the source of truth for deployment (D44).

AWS relaunched Amplify on 30 Nov 2026 (hosting, Postgres, auth and a generated API in one plan, free Basic plan, Mumbai region available). Only its frontend hosting is considered for us. Its database and auth don't fit the frozen stack (Spring Boot, Flyway, our own auth), and no Java hosting was found in the material read.

| # | Option | Status |
|---|---|---|
| 1 | Everything local on the laptop, plus a recorded backup video | **Stage 1 (now to M1)** and the standing fallback |
| 2 | Frontend hosted (Amplify or another static host), backend and database local | **Stage 2**, after M1 (spike S5b) |
| 3 | Everything in the cloud: hosted frontend, hosted backend and hosted database (earlier drafts called this Option B) | **Decided only after the S5c trial**, around M2 |
| 4 | One rented server running everything with Docker Compose | Not chosen: needs a card and server upkeep |
| 5 | AWS do-it-yourself (ECS Express Mode plus a managed database), or Amplify's own backend | Rejected: monthly cost floor, App Runner closed to new customers since 30 Apr 2026, and Amplify's backend conflicts with D17e and D17f |

**Locked staged plan (D43, ADR-011):**
1. **Stage 1, now to M1 (28 Dec):** everything stays local. No hosting work except the playbook.
2. **Stage 2, after M1, about 1 hour (S5b):** deploy the frontend only. Pass means Amplify is the frontend host, fail means another static host. Backend and database stay local.
3. **Stage 3, around M2 (4 Jan [A]), about 2 hours (S5c):** try one hosted backend and one hosted database. Adopt them only if they hold up (scheduled jobs, cold starts, `smoke.sh` against the hosted backend). Otherwise stay on Option 2 or 1.
4. **Always keep two fallbacks:** the local run and the 90-second recorded video.
5. **Ask the PS01 coordinator** whether a public URL matters (open item O16).
6. **Avoid:** Amplify's own backend, database and auth, and anything that needs real money.

Facts to remember (all U until tested):
- Supabase direct connections are IPv6 only, so IPv4-only networks need the session pooler. The transaction pooler needs prepared statements off (`prepareThreshold=0`). Run Flyway over a direct or session connection.
- Free Spring Boot hosts change quickly (Render sleeps after 15 minutes idle, Railway gives about $5 of usage a month, Koyeb and Cloud Run need a card). Check each provider's own page.
- On Amplify Basic, the site stops serving past its monthly data-transfer or request allowance (secondary source).

---

## AB-7 Build, reuse, buy, mock

| Component | Decision | Behind an interface? | Label | If it fails |
|---|---|---|---|---|
| Case ledger and hash chain | **Build** | no | Real | none, it is the core |
| Payment gateway | **Build emulator.** Verifier and controller shape reused | `PaymentGateway` | **Simulated** | Chaos page can still fire signed callbacks |
| Nudge senders | **Mock** | `ChannelSender` | **Simulated** | Log table |
| Lender credit event and LMS feed | **Mock:** a "simulate lender credit" button. CSV upload is real | `LenderFeed` | **Simulated** | Seed script |
| Auth, roles, error format | **Reuse** (verdict below) | no | Real | Rewrite from Initializr |
| Flyway setup | **Reuse** setup, **rewrite** SQL for Postgres | no | Real | none |
| Speech | Chrome (third party) | no | Real. Default mode needs network and sends audio to a server. On-device mode is tested in S1 (U) | Typed note |
| LLM | **Free-tier SaaS** (Gemini) | `NoteExtractor` | Real, optional | Cached demo output, then manual form |
| Hosting and database | Free tier, decided after S5 | no | Real | Laptop |
| Frontend | **Build new** (never reuse GharSe's) | | Real | none |
| Synthetic data generator | **Build**, fixed seed | | Synthetic | Pre-generated CSV |
| Borrower dispute page | **Build**, stretch only | | Real | Manager logs it on the borrower's behalf |

### GharSe reuse verdict: reuse the listed pieces after review

- **Copy:** `ApiResponse`, the exception classes and `GlobalExceptionHandler`, `JwtUtil`, `AuthenticatedUser`, `JwtAuthFilter`, the `SecurityConfig` skeleton, the signature verifier (renamed `HmacSignatureVerifier`, secret configurable), and the webhook controller shape.
- **Copy the idea only:** `PaymentWebhookService`. Pattern: lock the row, check the state, compare the amount, act once.
- **Never copy:** the frontend, `PaymentService`, the MySQL migrations.
- **Fixes while copying:** CORS from config; default profile off `dev`; handle duplicate keys explicitly instead of a generic 409; roles replaced with ours; GharSe-specific error message removed; amount mismatch and unparseable callbacks recorded as events (a TODO at spike level); check git history for any old committed JWT secret and use a fresh one regardless.
- **Time-box: 3 hours.** The clock starts when file copying starts, not during environment setup. **Pass:** the app starts on Postgres with Flyway applying all migrations; login plus `/v1/me` gives 401 / 200 / 401 correctly; the S3 tests are green; `smoke.sh` prints `ALL OK`.
- **Bail-out:** if not green at 3 hours, restart from a Spring Initializr project and copy only the pure classes (`ApiResponse`, the exceptions, `JwtUtil`, the verifier).
- **Outcome (10 Dec 2026, reported by Meet): pass.** The copied files compiled after the package rename, all tests and the build passed, and the S3 scenarios and `smoke.sh` gave the expected output (a replayed callback gave exactly 1 posting). Not yet recorded: the actual hours taken, and any dependency or code changes needed beyond the sprint commands (for example a Flyway Postgres module or the JDBC starter). Add them to ADR-003 and ADR-004 if there were any.

---

## AB-8 Delivery

**Environments**

| Env | How | Notes |
|---|---|---|
| Local | WSL Ubuntu, Docker Postgres, `./gradlew bootRun`, Vite dev server | Phone reaches it by `adb reverse` or same Wi-Fi (both U, tested in S5) |
| Demo | Local laptop until M1; after that per the staged hosting plan (D43): hosted frontend, and a hosted backend and database only if the S5c trial passes | |

No separate preview environment: for four people it is not worth the effort.

**Repo layout**

```
repo/
├── backend/            # Gradle project, docker-compose.yml, .env (gitignored), .env.example
│   └── src/main/java/com/recoveriq/backend/{platform,ledger,cases,payments,policy,promises,field,insights,demo}
├── frontend/
├── docs/               # architecture/, 00-brief.md, 02-decisions.md ...
├── scripts/            # smoke.sh and helpers
├── .github/workflows/ci.yml
├── AGENTS.md  STATUS.md  CHANGELOG.md
```

**CI (GitHub Actions), set up now.** On every pull request and push to `main`, GitHub starts a clean machine with a Postgres container and runs `./gradlew build` (compile plus tests). It catches "works on my machine", broken or clashing migrations, and protects the single reviewer's time. Deploy-on-merge (CD) is added only after S5 decides hosting. The workflow file is in the Actions section of the project chat. Branch rule: require a pull request and a passing build before merge. Reported applied by Meet on 10 Dec. The first CI run result is not yet recorded.

**Public repo (10 Dec 2026).** The GitHub repo is public. So: `backend/.env` must stay gitignored and never be committed (check history with `git log --all --full-history -- backend/.env`); CI uses throwaway test values only; everything under `docs/` is publicly readable, including the RBI notes, future scope and this blueprint, so keep out anything you would not show another team; Actions minutes are free for public repos (U).

**Process:** one branch per slice. Sanskar reviews and merges. PRs stay small (about 300 changed lines or less). CI must be green before review. First thing the reviewer checks: do module dependencies still point one way?

**Chaos page.** A demo and test page, visible only to staff and off by default (config flag). Buttons break things on purpose so the system's guarantees become visible:

| Button | What happens | What a judge sees |
|---|---|---|
| Replay payment callback ×2 | The emulator sends the same signed callback twice | "Callback 1 applied. Callback 2 duplicate. Postings: 1" |
| Send callback with bad signature | Sent with a wrong signature | Rejected, case stays unpaid |
| Simulate lender credit | Fires the simulated lender confirmation | Case moves from "collected, pending credit" to Paid |
| Set clock to 19:05 | Switches the injectable clock, with a visible "DEMO CLOCK" banner | Next nudge is blocked, "why?" shows the rule |
| Tamper with a row | Edits one event directly in the database | Verify chain fails at that exact event |

The tamper button runs a raw `UPDATE`, which the app itself never does. Demo endpoints exist only when the flag is on. `smoke.sh` calls the same endpoints.

**Demo single points of failure**

| Risk | Mitigation |
|---|---|
| Free host sleeps or is slow to start | Pre-warm before judging, or run from the laptop |
| Venue Wi-Fi fails | Laptop-hosted backend plus a hotspot, and a 90-second recording |
| Speech or LLM needs internet | Typed-note fallback and cached AI output |
| Phone GPS blocked | Geolocation needs HTTPS or localhost. Test the exact URL on the demo phone |
| Free Postgres pauses when idle | Check in S5. Fallback: local Postgres |
| Demo clock looks like cheating | Permanent "DEMO CLOCK" banner |

---

## AB-9 Risk and de-risking

Five spikes, each at most 2 hours, with pass/fail rules, are in `spikes.md`: S1 speech and LLM Hindi, S2 offline queue, S3 duplicate-safe payments, S4 hash chain, S5 hosting and phone access (with S5b, a 1-hour frontend-only deployment, and S5c, a 2-hour hosted backend and database trial). S3 **passed** on 10 Dec inside the GharSe sprint (reported by Meet). S1, S2, S4 and S5 are still to run.

**Walking skeleton (target 21 Dec [A], a week before M1):** the thinnest chain through everything. CSV upload → case created as an event → rule score → assigned → agent worklist in the PWA → check-in → collect via UPI link → emulator sends a signed callback → case Paid → chain verifies. It runs from a clean clone with `docker compose up`, `./gradlew bootRun` and `npm run dev`, and `smoke.sh` passes, including the ×2 replay giving 1 posting.

---

## AB-10 Evolution (described, not built)

| | Pilot (what we show) | ~10× | ~100× |
|---|---|---|---|
| Shape | One branch, one portfolio, CSV or API feed | More branches. Indexes, connection pool, a second app instance | Many regions and lenders |
| Jobs | `@Scheduled` in the app | Leader-only jobs so two instances do not both run them | Separate worker |
| Data | One Postgres, one event table | Read replica for dashboards | `case_event` partitioned by tenant and portfolio (IDs already on every row) |
| Payments | Direct webhook handling | Same | Queue in front of webhooks |
| Hash chain | Per case | Same | Per-case chains are independent, so they scale sideways. Head-hash anchoring added |
| Integrations | CSV | LMS/CBS adapter | Multiple lender adapters |

**Deliberately not built:** microservices, a message broker, Kubernetes, multiple databases, custom auth, ML scoring, real payments or senders, device locking, retention and legal-hold jobs, DPDP compliance work, call recording.

---

## AB-11 ADR log

Full records are in `adr-log.md`.

| ADR | Decision | Status |
|---|---|---|
| 001 | One Spring Boot app, modules inside, one Postgres | Accepted |
| 002 | Summary tables updated in the same transaction as the event, with a rebuild script | Accepted |
| 003 | Reuse listed GharSe pieces after review, 3-hour clock, bail-out | Accepted |
| 004 | Toolchain and delivery baseline: Gradle, Spring Boot 4.1.x, Java 17, Postgres 18, Flyway, GitHub Actions CI | Accepted |
| 005 | One writer per case: row lock, server-side ordering, SHA-256 chain, tamper-evident only | Accepted |
| 006 | Policy engine with block / record-and-flag modes, versioned config, India-time clock | Accepted |
| 007 | AI behind an adapter, runs after sync, schema-validated suggestions the agent confirms | Accepted |
| 008 | Demo and chaos endpoints behind a config flag, off by default | Accepted |
| 009 | Borrower dispute link on the receipt | **Proposed, stretch** |
| 010 | Money in integer paise | Proposed, confirm in system design |
| 011 | Staged hosting plan: local until M1, deploy the frontend, then trial a hosted backend and database | Accepted |

---

## AB-12 Hand-off to system design

**Locked:** ADR-001 to ADR-008, ADR-011 (staged hosting plan), the module table (M1-M8, Client, Demo), four roles with L1 above L2, the build/reuse/mock map, the demo and chaos flag rule.

**Conventions for the brief:** money in paise (pending ADR-010) · camelCase JSON · UTC ISO-8601 timestamps in the API, India time for rule decisions · shared `ApiResponse` shape, with a stable `code` field added at contract freeze · staff accounts seeded, no public sign-up · Flyway files named by timestamp.

**System design must define:** event schema and registry with versions (O1) · hash canonical form and verify API (O2) · sync protocol (O4) · rule format and "why blocked" payload (O5) · permission matrix with L1/L2 scopes (O6) · OpenAPI and error codes (O7) · data model (O8) · job specs (O9) · emulator and chaos page spec (O10) · note schema and redaction rules (O12) · scoring config format · synthetic generator (O15).

### Stretch item (not in the submitted PPT)
**Borrower dispute link on the receipt (ADR-009).** The receipt carries a link containing a token tied to that one receipt. A small public page shows amount, date and agent ID with one text box. Submitting adds a `DISPUTE_RAISED` event to the case. The L2 manager sees it first and resolves it with a correction event (old events are never edited). L1 handles escalations. The Executive role is read-only and does not resolve tickets. It aligns with RBI para 100AA (V: a recovery grievance mechanism, and grievance details on every recovery communication). It also feeds the complaint-adjusted leaderboard (D18). For cash it gives a record and a pattern, not proof. Estimate about 4-6 hours [A]. Build only if capacity allows. **Fallback:** the manager logs the dispute on the borrower's behalf, using the same event type, so the page can be added later with no other change. Suggested `CHANGELOG.md` line: *10 Dec 2026, stretch added: borrower dispute link on receipt (ADR-009). Not in the submitted PPT. Build only if capacity allows.*

### Architecture fitness report (FAILs only)

| Check | Result | Fix |
|---|---|---|
| Each module has one owner | **FAIL** | Team fills the ownership map in AB-4 |
| Scope fits capacity | **FAIL (unknown)** | The 126 estimate-hours were set before the five spikes (about 9 h), the 3-hour GharSe sprint (now done; record the actual hours) and the chaos page. The hosting trials S5b and S5c add about 3 h. Confirm they fit, or add about 12 h and re-check M1 |
| Versions verified | **Partial** | Verified: Boot 4.1.1, Java 17, jjwt 0.12.6 (build file), Postgres 18 with Flyway running locally and tests green (reported 10 Dec), Vite, GitHub action majors. Not yet pinned: React, IndexedDB wrapper, PWA plugin. Record the exact Flyway/Postgres dependency lines used in the sprint. Pin at scaffold and commit the lockfile |

Everything else passes.

### Idea impact note
Demo step 3 (airplane mode + spoken Hindi + AI) may have to become "note typed or dictated offline, AI suggestion after sync". The slides say "speech-to-text" generally, so this is not a conflict. Spike S1 decides.

### Open items
Judging weights [?] · screening-pitch date [?] · team leader and member names [?] · whether 100L applies per agent or per agency (U) · DPDP Rules, the 2025 NBFC IRAC text and the pre-2027 recovery rules, not read · ownership map · capacity re-check · ADR-009 (stretch) · frequency-cap default value · ADR-010 (paise) · first CI run result · re-check Gemini's live data terms and on-device Hindi speech support (S1) · whether the event requires or rewards a public demo URL (ask the PS01 coordinator) · full-cloud hosting decision after S5c · actual sprint hours and any extra dependencies · reconcile the submitted PPT with `02-decisions.md`.