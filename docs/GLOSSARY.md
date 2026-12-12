# GLOSSARY: RecoverIQ

One name per concept. Use these exact words in code, API fields, database tables, screens, docs and prompts. If a new term is needed, add it here first.

Last updated: 10 Dec 2026

## Domain terms (collections)

| Term | Meaning | Do not call it |
|---|---|---|
| **Account** | The loan or credit line as it arrives in the lender's CSV. Input data only | Case (once imported) |
| **Case** | One overdue account inside RecoverIQ. Exactly one case per account | Account, file, ticket |
| **DPD (days past due)** | Days since the first unpaid instalment. Drives the overdue band | Overdue days, ageing (in code) |
| **Overdue band** | SMA-0 (up to 30 days), SMA-1 (31-60), SMA-2 (61-90), NPA (over 90). From the RBI 2021 circular | Bucket (in code), stage |
| **EMI** | One scheduled instalment | Installment, instalment (in code) |
| **Promise to pay (PTP)** | A borrower's promised date and amount | Promise (in code), commitment |
| **Broken promise** | A PTP whose date passed with no matching payment | Missed promise |
| **Dispute** | A borrower says a record or receipt is wrong | Complaint (in code), grievance (except for the RBI grievance mechanism) |
| **Grievance** | The formal RBI-required complaint route with an officer's details. Used in the RBI sense only | Dispute |
| **Hardship flag** | Suggested or recorded sign of financial distress. Used for routing only, never for scoring | Distress flag |
| **Contact window** | 08:00 to 19:00 India time. The only hours for contacting a borrower | Calling hours, quiet hours |
| **Frequency cap** | Maximum messages or calls per borrower in a period. Value is config, "our default, not RBI-mandated" | Rate limit (that means something else) |
| **Do-not-contact** | A flag that blocks all contact until a date | Opt-out |

## People and roles

| Term | Meaning |
|---|---|
| **Agent** | Field collection agent. Works the worklist on the phone |
| **L2 Manager** | Manages a team. Reassigns cases, handles escalations and disputes |
| **L1 Manager** | Above L2. Covers several teams or the branch. Can verify the audit trail |
| **Executive** | Read-only dashboards with masked borrower data |
| **Borrower** | The person who owes the money. Never a user of the app |
| **Staff user** | Any of the four roles above. Accounts are seeded, with no public sign-up |

## Money and payments

| Term | Meaning | Do not call it |
|---|---|---|
| **Payment attempt** | One request to pay an amount, with its amount in paise | Payment (ambiguous), order |
| **Gateway** | The payment provider. Simulated in this project | Razorpay (that is GharSe) |
| **Gateway event ID** | The unique ID the gateway gives each callback. Used to reject duplicates | Transaction ID |
| **Callback / webhook** | The gateway's server calling ours to report a payment | Notification |
| **Posting** | The single record that a payment was counted. At most one per payment attempt | Entry, booking |
| **Paid** | A payment confirmed by a verified callback, or cash confirmed by lender credit | Collected |
| **Collected, pending credit** | Cash taken by an agent, not yet confirmed as deposited with the lender | Paid |
| **Lender credit** | Confirmation that money reached the lender. Simulated | Settlement |
| **Amount in paise** | All money is stored as whole paise (1 rupee = 100 paise) | Decimal amount |

## Event log and trust

| Term | Meaning | Do not call it |
|---|---|---|
| **Event** | One recorded fact about a case: payment, visit, note, promise, rule decision. Never edited or deleted | Log entry, action (in code) |
| **Event log** | The insert-only table holding all events | Audit table |
| **Summary table** | A table with one row per case (status, score, agent), updated in the same transaction as each event. Rebuildable from the log. Not a source of truth | Projection (in product docs), view |
| **Idempotent** | Doing the same thing twice has the same effect as once | Safe to retry (too vague) |
| **Client event ID** | UUID made on the phone for each offline action. Unique | Request ID |
| **Claimed time** | The phone's clock time. Stored, never trusted for ordering | Timestamp |
| **Server time** | The server's receive time. The only time used for ordering and rules | Created at |
| **Hash chain** | Each event stores a SHA-256 fingerprint that includes the previous event's fingerprint. Shows tampering, does not prevent it | Tamper-proof, blockchain |
| **Verify** | Recomputing the chain to find the first event that doesn't match | Check, validate |
| **Policy version** | The version of the rules config used for a decision. Stored with each decision | Rules version (ambiguous) |
| **Block / record-and-flag** | Policy modes. Block stops an action. Record-and-flag keeps a late-reported action and marks it | Reject (for late events) |

## Build and delivery

| Term | Meaning | Do not call it |
|---|---|---|
| **Adapter** | An interface in front of anything external (gateway, SMS, LLM), so a simulated version can replace it | Wrapper, service |
| **Simulated** | A stand-in we built, always labelled in the UI and docs | Fake (in UI text), mock (in UI text) |
| **Synthetic** | Generated data with no real people. Always labelled | Test data (in UI text) |
| **Demo clock** | The fake time shown during a demo, with a visible banner | Clock |
| **Chaos page** | A staff-only, flag-gated demo page with buttons that break things on purpose to show the guarantees hold | Test page |
| **Spike** | A short, time-boxed experiment with a pass/fail rule | POC, prototype |
| **Walking skeleton** | The thinnest end-to-end slice through every layer | MVP |
| **Smoke test** | A quick script that checks the running system still works. `scripts/smoke.sh` | E2E test |
| **Flyway migration** | A numbered SQL file that changes the database. Runs once, in order. Never edited after it has run | Schema change (in code) |
| **CI** | GitHub Actions. Builds and tests every pull request on a clean machine | Pipeline (in these docs) |
| **CORS** | The browser's rule for which website origins may read our API responses. Set in config | Auth |
| **Module** | One package under `com.recoveriq.backend`, such as `ledger` or `payments` | Service, component |
| **Redaction** | A step inside the AI adapter that strips names, phone numbers, account numbers and addresses from note text before any external call. Never sends the case ID | Masking (that means hiding fields from a role in the UI) |
| **On-device recognition** | Speech-to-text that runs on the phone (`processLocally`), so audio and transcript never leave it. Availability for Hindi is unverified | Offline mode (offline means no network, which is a separate issue) |
| **Unpaid tier** | Gemini's free tier. Google may use content submitted to it to improve products, so synthetic data only | Free plan |
| **Host / deploy** | Run the program on a computer others can reach / get it built and running there | Publish |
| **Cold start** | The delay when an idle hosted program must start again | Slow server |
| **Tunnel** | A public HTTPS URL that forwards to a program on a laptop | Proxy |
| **Mixed content** | An HTTPS page calling an HTTP address, which browsers block | CORS error |
| **Staged hosting plan** | Local until M1, then frontend only, then a hosted backend and database trial (D43) | Deployment |