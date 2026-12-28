# SPIKES: RecoverIQ, v1.1 (20 Dec 2026)

Team **TheCodeCircuit** · Save as `docs/architecture/spikes.md`. Companion to `blueprint.md` and `adr-log.md`.
A spike is a short experiment with a pass/fail rule, run *before* we commit to a decision. Each is at most 2 hours. Record the result in the table at the bottom, and if a spike fails, revisit the linked ADR.

## Overview

| ID | Question | Linked decision | Time-box | Owner | Status |
|---|---|---|---|---|---|
| S1 | Does Hindi and English speech work (offline, on-device or online), and does the LLM extract fields reliably after redaction? | ADR-007, tension C2 | 2 h | (team fills) | Not started |
| S2 | Does the offline queue replay without duplicates or losses? | AB-5 offline sync, R12 | 2 h | | Not started |
| S3 | Does the payment state machine hold under duplicate and parallel callbacks? | ADR-003, R9 | 1.5 h | | **Pass** (10 Dec, reported by Meet) |
| S4 | Does the per-case hash chain survive concurrent writers and tampering? | ADR-005, R14 | 1.5 h | Sanskar | **Pass** (20 Dec, prototype) |
| S5 | Can we host it, and does the phone reach it over a usable URL? Includes S5b (frontend-only deployment, after M1) and S5c (hosted backend and database trial, around M2) | tension C5, ADR-004, D43, ADR-011 | 2 h + 1 h (S5b) + 2 h (S5c) | | Not started |

---

## S1: Speech and LLM in Hindi and English

**Hypothesis:** an agent can dictate a note offline, or failing that we can still capture it as text and let the LLM fill the form after sync.

**Experiment:**
1. **(a)** On the demo Android phone, test Chrome's Web Speech API in its default mode in airplane mode, Hindi and English. By default Chrome sends audio to a server, so expect this to fail offline.
2. **(a2)** Test the on-device mode: set `recognition.processLocally = true` with `lang` set to Hindi (`hi-IN`) and English (`en-IN`). Check `SpeechRecognition.available(...)` and try `SpeechRecognition.install(...)` for the Hindi model while online, then repeat in airplane mode. Whether the demo phone's Chrome supports this, and whether an on-device Hindi model exists, is U.
3. **(b)** Test the phone keyboard's microphone with the Hindi language pack downloaded (may work offline, U).
4. **(c)** Write 10 realistic, fully synthetic notes (reason, promised date, amount, dispute, hardship) in Hindi and English. Put a fake name, phone number and account number in some of them. Run them through the redaction step, then through the Gemini adapter, asking for the fixed JSON schema (enum reason codes, date, amount, two yes/no flags).

**Pass:** usable offline text in at least 8 of 10 spoken sentences by (a), (a2) or (b), **and** valid schema-conforming output on at least 8 of 10 notes.
**Privacy checks (same run):**
- Record, for each speech path, whether audio stays on the device (a2) or goes to a server (a). Prefer (a2) if it passes for Hindi.
- Redaction removes every fake name, phone number and account number before the Gemini call, and the case ID is never sent.
- Use only team-written synthetic notes. No real names, numbers or accounts anywhere in tests or demos.
- Re-read Gemini's live data terms. The October 2025 version says the unpaid tier may use content to improve Google products and human reviewers may read it, so the unpaid tier stays synthetic-only.
**If it fails:** typed note queued offline, AI suggestion after sync, cached demo output. Demo step 3 is reworded to "note typed or dictated offline, AI suggestion after sync". Slides say "speech-to-text" generally, so no slide changes.
**Record:** test phone and Chrome version, whether `processLocally` and an on-device Hindi model were available, how many of 10 passed per path, whether redaction caught every fake identifier, the Gemini free-tier limits and current data terms seen (U until checked).

## S2: Offline queue and idempotent replay

**Hypothesis:** an IndexedDB outbox plus client-generated event IDs gives 0 duplicates and 0 lost actions, even if the app is killed mid-sync.

**Experiment:**
1. Build a PWA page that saves actions (check-in, collect, note, promise) in IndexedDB, each with a UUID and claimed time.
2. Build a batch endpoint: for each event, answer *applied*, *duplicate*, or *rejected with reason*. Unique constraint on `client_event_id`.
3. Go to airplane mode, record several actions, kill the app at random points during sync, reconnect, replay twice.
4. In the same test, check that GPS check-in works on the phone (Geolocation needs HTTPS or localhost).

**Pass:** 0 duplicates and 0 lost over 20 runs, and the app shows its sync state correctly.
**If it fails:** reduce to 2 event types and add an explicit "Sync now" button (cut line 4 in D11).

## S3: Payment state machine under duplicates and parallel callbacks

**Hypothesis:** a row lock, a unique gateway event ID and a unique posting per payment make "exactly one posting" a database guarantee.

**Experiment (inside the GharSe sprint, part B3-B5):**
- Tables `payment_attempt`, `gateway_event` (UNIQUE `gateway_event_id`), `posting` (UNIQUE `payment_attempt_id`).
- `PaymentConfirmationService.confirm(...)`: lock the payment row, insert the event with `ON CONFLICT DO NOTHING`, create the posting only for the first correct-amount event.
- Tests: same event twice in a row; same event ×10 in parallel; ×10 *different* event IDs for one payment in parallel; wrong amount; unknown payment.
- Signature unit tests: valid, wrong, tampered body, missing header, no configured secret.
- `scripts/smoke.sh`: login, protected endpoint, signed callback, replay, bad signature, posting count.

**Pass:** exactly 1 posting in every duplicate scenario, a wrong amount is recorded but never posts, an invalid signature returns 400, no 500 on a duplicate key, `smoke.sh` prints `ALL OK`.
**If it fails:** rely on the row lock alone and serialise callbacks per payment.
**Result (10 Dec 2026, reported by Meet): pass.** All tests passed (including the ×10 parallel scenarios), the build passed, and `smoke.sh` gave the expected output with a replayed callback producing exactly 1 posting. Not yet recorded: time taken and test counts.

## S4: Hash chain under concurrency and tampering

**Hypothesis:** with one writer per case (row lock) the chain stays valid, and a single edited row is detected at exactly that event.

**Experiment:**
1. Append 50 events to a case, with several concurrent writers.
2. Run `verify(case)`; expect valid.
3. Edit one stored row directly in the database.
4. Run `verify(case)` again; expect failure naming that event.

**Pass:** the chain is valid after concurrent appends, and the tamper is detected at the exact event.
**If it fails:** use `pg_advisory_xact_lock` for a strict one-writer-per-case guarantee.
**Remember:** this is tamper-**evident**, not tamper-proof (ADR-005).

**Result (20 Dec 2026, run by Sanskar): pass.** Standalone prototype (`S4HashChain.java`), not the real ledger. PostgreSQL 18.7 in Docker, Java 21, Xubuntu VM.
- 10 concurrent writers x 5 appends gave 0 failed appends and `VALID: 50 events` in 6 of 6 runs.
- Tamper test: a direct `UPDATE` of event 27 gave `INVALID at event 27: content does not match its hash`.
- Attack set (each rolled back afterwards): payload edit of event 27, actor edit of event 10, delete of event 20 and delete of the latest event were all detected.
- **Known limit, confirmed:** deleting the latest event **and** rewriting the stored head is not detected (`VALID: 49 events`). The chain is tamper-evident, not tamper-proof. Fix path: anchor the head hash outside the table (head-hash anchoring, AB-10).
- Without the row lock, 45 of 50 appends failed (sequence collisions on the primary key). The chain stayed valid, so the lock keeps writers in order and prevents lost appends. It does not rescue a corrupted chain.
- `pg_advisory_xact_lock` was not needed.
- **Not tested:** the real `case_event` table, Flyway migrations, the app's own transactions, a replay of the full chain after a summary rebuild.

**Carry into system design (O2):**
- Include the case ID in the hash. The blueprint's list (previous hash, sequence, type, version, payload, server time, actor) leaves it out, and the prototype showed it is cheap to add. It stops an event being moved to another case.
- Store the payload as `text`, not `jsonb`, or hash a separately stored canonical string. `jsonb` reorders keys and would break the hash.
- Cut timestamps to microseconds before hashing, because Postgres stores microseconds.
- Write each hashed field as `length:value` so two different events cannot give the same hash input.
- Keep one row per case to lock (the prototype used a small per-case head row that also stores the latest sequence and hash).

## S5: Hosting, cold start and phone access

**Hypothesis:** the backend, database and PWA can run from a free host, or from the laptop, reachable by the demo phone over a URL that allows GPS.

**Experiment:**
1. Deploy a hello-world (Spring Boot + Postgres + static PWA) to a free tier. Record cold-start time, memory use, and whether the free Postgres pauses when idle. Check each provider's current free-tier limits (U until read).
2. Open it on the demo phone over HTTPS and confirm the GPS permission prompt appears.
3. Separately test the laptop path: `adb reverse` so the phone sees `localhost`, and the same-Wi-Fi address (which needs its origin on the CORS list).

**Pass:** cold start under about 20 seconds or pre-warmable, fits the host's memory, GPS prompt works.
**If it fails:** laptop-hosted demo, with a hotspot and the 90-second recording as backup.

### S5b: Amplify frontend test (added 11 Dec 2026)

**Why:** AWS relaunched Amplify on 30 Nov 2026 (hosting, Postgres, auth and a generated Data API in one plan). Only its static frontend hosting is considered for us. Its database and auth don't fit the frozen stack (Spring Boot, Flyway, our own auth), and no Java hosting was found in the material read. This is Stage 2 of the locked hosting plan (D43): deploy the frontend only, after M1 (28 Dec). The backend and database stay local until S5c.

**Time-box:** 1 hour. **Owner:** team fills.

**Experiment:**
1. Sign up on the Basic plan with a Google or GitHub account. Record whether a card is asked for, and whether the Mumbai region can be selected.
2. Connect the repo and deploy `frontend/`. Check that the build works from the monorepo subfolder (U).
3. Open the live URL on the demo phone: install the PWA, check the GPS permission prompt, and reload in airplane mode.
4. Add the Amplify domain to `CORS_ALLOWED_ORIGINS` and call a backend over HTTPS.
5. Record build time, any plan limits hit, and anything confusing.

**Pass:** live HTTPS URL about 15 minutes after first sign-in, the PWA installs, the GPS prompt works, an API call from the Amplify origin succeeds, and no card was required.
**If it fails:** use another static host (for example GitHub Pages, Vercel or Netlify) and settle hosting after S5.
**Decision rule:** pass means Amplify is the frontend host. Fail means use another static host. Either way the backend and database stay local until S5c.

**Not covered by this test (moved to S5c below):**
- (a) Spring Boot connecting to Supabase Postgres. Supabase direct connections are IPv6 only, so an IPv4-only network needs the session pooler. If the transaction pooler is used, JDBC needs `prepareThreshold=0`. Run Flyway over a direct or session connection (U until tested).
- (b) A free host for Spring Boot. Render, Railway, Koyeb and Cloud Run each have different sleep, credit or card rules, and these change often. Check each provider's own page.
- (c) On Amplify Basic, the site stops serving past its monthly data-transfer or request allowance (reported as 100 GB and 1 million requests, secondary source, U). Fine for a demo, but know it.

### S5c: Hosted backend and database trial (added 12 Dec 2026)

**When:** around M2 (4 Jan [A]), only after S5b. **Time-box:** 2 hours. **Owner:** team fills.

**Why:** the locked hosting plan (D43) keeps everything local until M1 and tries the full-cloud setup only if one hosted backend and one hosted database hold up. The full-cloud setup is decided only after this trial.

**Candidates (pick one of each; free limits change often, see `Deployment_Playbook.md`):**
- Backend host: Render, Railway, Fly.io, Google Cloud Run or Oracle Always Free.
- Database: Supabase or Neon free plan.

**Experiment:**
1. Create the hosted Postgres. Record its limits, region and idle behaviour (Supabase pauses after a week, Neon scales to zero after 5 minutes).
2. Run the Flyway migrations against it from your laptop over a direct or session connection. Record any driver setting needed (for a transaction pooler, `prepareThreshold=0`; an IPv4-only network needs Supabase's session pooler).
3. Deploy the Spring Boot backend (Docker image or the host's build) with every setting as an environment variable (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `GATEWAY_WEBHOOK_SECRET`, `CORS_ALLOWED_ORIGINS`). Record build time and memory use.
4. Call it from the hosted frontend (S5b) over HTTPS. Confirm CORS works.
5. Leave it idle past the host's sleep time, then call it. Record the cold-start time.
6. Check that scheduled jobs (`@Scheduled`) still run, or can be triggered safely, after a wake-up. Run `scripts/smoke.sh` against the hosted URL and confirm a replayed callback still gives exactly 1 posting.

**Pass:** migrations apply, `smoke.sh` prints `ALL OK` against the hosted backend, cold start under about 60 seconds (or pre-warmable before judging), scheduled jobs are not silently lost, and no card or payment is needed.
**If it fails:** keep Option 2 (frontend hosted, backend and database local) or Option 1 (everything local), and record why.
**Decision rule:** pass means adopt the full-cloud setup (Option 3) and record the chosen providers in `Deployment_Playbook.md`. Fail means Option 2 or 1 stays.

---

## Walking skeleton

**Target:** 21 Dec 2026 **[A]**, a week before milestone M1 (28 Dec). Contract freeze is targeted for about 16 Dec **[A]**.

**The thinnest end-to-end slice:** CSV upload → case created as an event → rule score → assigned → agent worklist in the PWA → check-in → collect via UPI link → emulator sends a signed callback → case Paid → hash chain verifies.

**Acceptance:**
- Runs from a clean clone with `docker compose up -d`, `./gradlew bootRun` and `npm run dev`.
- `scripts/smoke.sh` passes, including a callback replay ×2 giving exactly 1 posting.
- CI is green on the pull request that adds it.
- Everything simulated is labelled.

---

## Results log (fill in as spikes finish)

| ID | Date | Result (pass / fail / partial) | What we measured | Decision changed? | Linked ADR updated? |
|---|---|---|---|---|---|
| S1 | | | | | |
| S2 | | | | | |
| S3 | 10 Dec 2026 | pass (reported) | All S3 tests green, `smoke.sh` replay gave 1 posting, bad signature rejected | No | ADR-003 |
| S4 | 20 Dec 2026 | pass | 10 concurrent writers x 5 appends gave `VALID: 50 events` in 6 of 6 runs. Edit of event 27 detected at event 27. Edits (10, 27), mid-chain delete and latest-event delete all detected. Known limit: delete latest event plus rewrite head is not detected. Without the lock, 45 of 50 appends failed. Postgres 18.7, Java 21, prototype only | No | ADR-005 (add case ID to the hash, text payload, anchoring note) |
| S5 | | | | | |
| S5b (Amplify) | | | | | |
| S5c (hosted backend + DB) | | | | | |
| GharSe sprint | 10 Dec 2026 | pass (reported) | Compiled after rename, all tests and build green, login and `/v1/me` correct. Hours taken: not yet recorded | No | ADR-003, ADR-004 |
