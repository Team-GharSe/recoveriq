# DEPLOYMENT PLAYBOOK: RecoverIQ, v1.0 (12 Dec 2026)

Team **TheCodeCircuit** · PS01 Fintech · Quasar 5.0 · Save as `docs/Deployment_Playbook.md`.
**This is the source of truth for everything about deployment (D44).** The staged plan in section 0 is LOCKED (D43, ADR-011). Append to this file after each stage, starting after Stage 2. Do not rewrite history; add dated entries (section 12).

**Labels:** **V** read on the provider's own page or docs · **S** secondary source (article, comparison, community post) · **U** unverified · **A** assumption.
Research date: **11 Dec 2026**. Free plans changed several times in 2026, so **re-check each provider's own page before relying on any number here.**

---

## 0. The locked plan (D43, ADR-011)

| Stage | When | Time | What | Pass | If it fails |
|---|---|---|---|---|---|
| **1** | Now to M1 (28 Dec) | none | Everything stays local on the laptop (Option 1). No hosting work except this playbook | n/a | n/a |
| **2** | After M1 | ~1 h (spike S5b) | Deploy the **frontend only**. Backend and database stay local (Option 2) | Live HTTPS URL in about 15 minutes, PWA installs, GPS prompt works, an API call from the hosted origin succeeds, no card needed | Use another static host. Stay on Option 1 |
| **3** | Around M2 (4 Jan [A]) | ~2 h (spike S5c) | Try **one hosted backend and one hosted database**. Adopt the full-cloud setup (Option 3) only if they hold up | Migrations apply, `smoke.sh` prints `ALL OK` against the hosted backend, cold start under about 60 s or pre-warmable, scheduled jobs not silently lost, no payment needed | Stay on Option 2 or 1 and record why |

**Always:** keep two fallbacks, the local run and the 90-second recorded video.
**Ask the PS01 coordinator:** whether a public demo URL is required or rewarded (open item O16). That answer matters more than any technical comparison.
**Avoid:** Amplify's own backend, database and auth (conflicts with D17e and D17f), and anything that needs real money (zero budget).

---

## 1. How deployment works (the short version)

RecoverIQ has three separate parts. Think of a restaurant.

| Part | Restaurant | What it is | Today |
|---|---|---|---|
| **Frontend** (React PWA) | The menu and decor | Static files (HTML, JavaScript, CSS) downloaded and run in the phone's browser | Vite dev server on the laptop |
| **Backend** (Spring Boot) | The kitchen | A program that must keep running and answering requests | `./gradlew bootRun` on the laptop |
| **Database** (Postgres) | The pantry | A program that stores data on disk and must never lose it | Docker on the laptop |

**Hosting** means running these somewhere other than your laptop, at a public address. **Deployment** means getting your code built and started there.

**The usual flow:**
1. Code is in GitHub.
2. **Build:** the frontend becomes a `dist/` folder (`npm run build`). The backend becomes a single `.jar` (`./gradlew build`).
3. **Publish or run:** static files go to a CDN. The `.jar` is started with `java -jar` on a server, often inside a Docker container.
4. **Public address:** the platform gives an `https://…` URL and handles the certificate. Phones need HTTPS for GPS and for installing a PWA.
5. **Environment variables:** your `.env` stays on your laptop (it is secret and gitignored). The same values are typed into the platform's settings page.
6. **Auto-deploy:** the platform redeploys when you merge to `main`. Our GitHub Actions is the CI half. This is the CD half.

**What changes versus localhost:** real URLs instead of `localhost`, secrets in platform settings, CORS must list the frontend's real URL, HTTPS everywhere, sleeping and cold starts on free tiers, and logs in a dashboard instead of your terminal.

---

## 2. Why there is no single free host for everything

The three parts need different things from a computer, and that decides what is cheap.
- **Frontend files** are just files. Serving them costs almost nothing, so static hosting is free almost everywhere.
- **A backend** is a program that must sit in memory waiting for requests. That costs CPU and RAM every minute, so free tiers make it **sleep** when idle and wake slowly (a **cold start**).
- **A database** needs a disk, backups and care. Losing data is the worst failure, so providers limit or pause free databases.

Some platforms bundle all three (new Amplify, Firebase, Vercel with add-ons), but a bundle usually comes with its own way of working. New Amplify's backend would replace Spring Boot and Flyway, which is why we rejected it.

**One way to put everything in one place:** rent one computer (a **VPS**) and run all three on it with Docker Compose (Option 4). It suits our design best, but it needs a card on most free offers and means you maintain the server.

---

## 3. What our stack needs from a host

| Need | Why |
|---|---|
| HTTPS everywhere | PWA install and GPS need a secure context. An HTTPS page cannot call an HTTP address (mixed content) |
| Backend always on, or pre-warmable | Scheduled jobs (broken-promise check, cash-not-credited check) use `@Scheduled`, which does not run while a host has the app asleep (A) |
| Postgres over a normal JDBC connection with transactions | Our exactly-once logic uses row locks (`SELECT ... FOR UPDATE`) and `ON CONFLICT DO NOTHING`. Flyway needs a direct or session connection |
| Secrets as environment variables | `.env` is never committed. The repo is public (D41) |
| CORS origins set to the frontend's real URL | `CORS_ALLOWED_ORIGINS` (ADR-004) |
| No card, no money | Zero budget |
| Region near India | Lower latency. AWS Mumbai (ap-south-1) is available for Amplify (V) |
| Demo resilience | Cold starts, venue network and paused free tiers are the main failure modes |

---

## 4. Frontend options

| Option | In one line | Current facts | Limits for us |
|---|---|---|---|
| **AWS Amplify Hosting (new, launched 30 Nov 2026)** | AWS's relaunched app platform; we would use only the static hosting | Free Basic plan, up to 25 apps and 2 backends, social sign-up, no card (V). Mumbai region available (V). Pro $20 and Pro Plus $45 a month (S). GitHub and GitLab only (S). Static sites need no adapter, Vite is auto-detected (S) | 11 days old at research time, thin docs, community mixed (S). Basic stops serving past about 100 GB or 1 million requests a month (S, U). Monorepo subfolder support unconfirmed (U) |
| **Vercel Hobby** | Popular frontend host, strongest with Next.js | Free for non-commercial personal use only (V). Pro is $20 a month with one deploying seat and $20 of usage credit, extra seats $20 each (V). Hobby reportedly has one developer seat (S) | A team of four may not collaborate on Hobby (S, U). Hobby usage limits reported as 100 GB bandwidth and 1M function invocations (S) |
| **Netlify** | Similar to Vercel | Free tier reported to allow commercial use, credit-based (S, U) | Not researched in depth |
| **GitHub Pages / Cloudflare Pages** | Free static hosting | Not researched in this round (U) | Known static hosts, check current limits |

---

## 5. Backend options (Spring Boot)

| Option | In one line | Current facts | Limits for us |
|---|---|---|---|
| **Laptop (local)** | Run `bootRun` on your machine | Free. Our current setup | Laptop must be on. Judges cannot use it |
| **Render free** | Simple host, free web service | Spins down after 15 minutes idle, about a minute to wake (S). Free bandwidth reported cut in 2026 (S) | Sleeping breaks scheduled jobs. Card requirements unclear (U) |
| **Railway** | Developer-friendly host | Free plan reported as $5 of usage a month, with sources disagreeing between $1 and $5 (S, U). Sleeps after 5 to 10 minutes idle (S) | Sleep and tiny credit |
| **Fly.io** | Runs containers near users | New Free plan from 23 Nov 2026: $1 credit for 7 days with no card, then $5 a month of usage with a card, up to 3 machines (S) | Card needed after a week |
| **Koyeb** | Container host | One free web service, 512 MB, regions reported as Frankfurt and Washington only, card with a hold needed (S) | No India region, card needed |
| **Google Cloud Run** | Runs containers, scales to zero | Always-free tier of about 2 million requests a month, card required (S) | Java cold starts, card needed |
| **Oracle Cloud Always Free** | A small always-on VM | Small AMD VMs plus Arm cores, card required, may reclaim an instance idle for 7 days (S). Figures disagree between sources (U) | Card, upkeep, reclaim risk |
| **Vercel container runtime** | Runs a Docker image as a function | Beta on all plans, runs on Fluid compute, scales down when idle, same function limits, databases must be external (V). Daemons: beta, production only, no inbound traffic (V) | Request-driven, so scheduled jobs and JVM cold starts are a risk (A) |
| **Amplify (new)** | n/a | No Java server hosting found in the material read (U) | Not an option |
| **AWS ECS Express Mode** | AWS container service | Replacement for App Runner, which closed to new customers on 30 Apr 2026 (V). Does not scale to zero, so a monthly cost floor (S) | Beyond a zero budget |
| **AWS Lambda** | Run code per request | Spring on Lambda works but cold starts are long (A) | Poor fit for scheduled jobs and row-lock flows |
| **VPS with Docker Compose** | Rent one computer, run everything | Needs a card on most free offers. Student credits may exist, check current offers (U) | You maintain security, HTTPS and updates |

---

## 6. Database options (Postgres)

| Option | In one line | Current facts | Limits for us |
|---|---|---|---|
| **Local Docker Postgres** | What we run now | `postgres:18` in `backend/docker-compose.yml` (V, ours) | Only reachable from your laptop |
| **Supabase free** | Managed Postgres plus extras we won't use | 2 active projects, 500 MB database, 5 GB egress, paused after 1 week of inactivity (V). Pro is $25 a month (V). No automatic backups on Free (S) | **Connections:** direct is IPv6 only unless you add IPv4 or use the session pooler (V). Transaction pooler needs prepared statements off (JDBC `prepareThreshold=0`) (V). Session-level advisory locks are lost in transaction mode (V). Run Flyway over a direct or session connection. Region for India not verified (U) |
| **Neon free** | Managed Postgres that scales to zero | 100 projects, 1 GB storage, 100 compute-hours a month per project, scales to zero after 5 minutes idle, no card (V) | First query after idle is slower. Spring Boot compatibility expected but untested (U) |
| **Amplify Postgres** | The bundled database | Serverless Postgres 17. Outside connections use a token from AWS credentials as the password, and Amplify does not set a `DATABASE_URL` (V). Schema changes are applied from SQL files in the repo on each deploy (V). Basic backends pause after 7 days idle and are not woken by a request (S) | Rejected: awkward for Spring Boot and overlaps with Flyway |
| **Render Postgres free** | Host's own database | Free instances reported to expire after a fixed window (S) | Not suitable for the whole event |

**Supabase is not special for us.** We would use only its plain Postgres, not its login or API. Neon deserves equal weight. Choose by testing both from Spring Boot (spike S5c).

---

## 7. Connecting a hosted frontend to a local backend (Stage 2)

The phone has to reach the laptop.

| Method | How | Limits |
|---|---|---|
| **USB `adb reverse`** | The cabled phone treats its own `localhost:8080` as the laptop | Needs a cable. Chrome may show a permission prompt when a public site calls a local address (U, test it) |
| **Same Wi-Fi address** (`http://192.168.x.x:8080`) | Phone calls the laptop's network address | **Blocked from a hosted HTTPS frontend** (mixed content) |
| **Tunnel** (ngrok, Cloudflare Tunnel) | A small program gives the laptop a public HTTPS URL | Free-plan limits and terms (U), and the URL may change |

Whichever method is used, the backend's `CORS_ALLOWED_ORIGINS` must include the hosted frontend's origin.

---

## 8. How hackathon teams handle deployment

These are guides from other hackathons, so treat them as patterns, not our event's rules (S).
- **A live URL often scores better.** One AI hackathon guide says a local-only demo judges cannot access is treated as if it did not work. Another says deployed projects earned bonus points and a live URL beats localhost.
- **Everyone records a backup.** Guides say to record a working demo, take screenshots and keep slides ready. An experienced winner and judge says live demos are rarely worth the risk.
- **They deploy early and lightly:** a free frontend host, one hosted backend, a managed database. Judges care about the product, not the stack.

**Our situation:** judging criteria are unknown (O16). The brief says live demo and CI/CD are optional for the online screening pitch, so a screen-shared local demo is fine there.

---

## 9. The five setups compared

| # | Setup | Stage | Main limits |
|---|---|---|---|
| 1 | Everything local, plus recorded video | **Stage 1** and the standing fallback | No public URL. Depends on your machine |
| 2 | Frontend hosted, backend and database local | **Stage 2** | Laptop must be on. A tunnel is fragile |
| 3 | Everything in the cloud | **Only if S5c passes** | Three providers, sleep and cold starts, free tiers change |
| 4 | One rented server with Docker Compose | Not chosen | Card and server upkeep |
| 5 | AWS do-it-yourself, or Amplify's own backend | Rejected | Cost floor, App Runner closed, backend conflicts with frozen stack |

---

## 10. Checklists

### 10.1 Stage 2 (spike S5b), about 1 hour
1. Sign up for Amplify on the Basic plan with a Google or GitHub account. Note whether a card is asked for and whether Mumbai is selectable.
2. Connect the GitHub repo. Set the app root to `frontend/` (U for monorepo support), build command `npm run build`, output directory `dist` (Vite default).
3. Set the API base URL as an environment variable. The variable name is decided at frontend scaffold (A: `VITE_API_BASE_URL`). **Never put a secret in a frontend variable. Everything in the browser is public.**
4. Deploy. Open the live URL on the demo phone, install the PWA, check the GPS prompt, reload in airplane mode.
5. Choose a connection method from section 7. Add the Amplify origin to `CORS_ALLOWED_ORIGINS`. Call the local backend from the hosted page.
6. Record the results in section 12.

### 10.2 Stage 3 (spike S5c), about 2 hours
1. Create the hosted Postgres (Supabase or Neon). Record limits, region and idle behaviour.
2. Run Flyway against it from your laptop (direct or session connection).
3. Deploy the Spring Boot backend with all environment variables set (section 10.3).
4. Call it from the hosted frontend over HTTPS and confirm CORS.
5. Leave it idle past the host's sleep time, then call it. Record the cold start.
6. Check scheduled jobs after a wake-up. Run `scripts/smoke.sh` against the hosted URL and confirm a replayed callback gives 1 posting.
7. Record the results in section 12, then adopt or reject Option 3.

### 10.3 Environment variables (from `application.yml`)

| Variable | Meaning | Notes |
|---|---|---|
| `DB_URL` | JDBC URL of Postgres | Default is local Postgres. Use the host's direct or session connection string |
| `DB_USER` | Database user | |
| `DB_PASSWORD` | Database password | Required |
| `JWT_SECRET` | Signs login tokens | At least 32 characters, generate with `openssl rand -hex 32`. New value per environment |
| `GATEWAY_WEBHOOK_SECRET` | Signs simulated gateway callbacks | New value per environment |
| `CORS_ALLOWED_ORIGINS` | Frontend origins, comma-separated | Must include the hosted frontend's URL |
| `SEED_DEMO_USERS` | Creates the four synthetic users | `true` for demos only |
| LLM key and model | For the note extractor | Added when the extractor is built |
| Demo/chaos flag | Enables chaos endpoints (ADR-008) | Name decided at build. Off by default |

Dev-only settings live in `application-dev.yml` and are activated only by `bootRun`, so a hosted run starts without them.

### 10.4 Before any demo
- Pre-warm the backend and database. Free databases may be paused (Supabase pauses after a week of inactivity).
- Open the public URL in a private window and on the demo phone.
- Confirm CORS, HTTPS and GPS on the exact URL.
- Seed the synthetic data and check the "synthetic" banner and the demo-clock banner.
- Have the local run ready and the 90-second video loaded.
- Phone charged, hotspot available.

---

## 11. Glossary (one line each)

| Term | Meaning |
|---|---|
| **Host** | Run your program on a computer others can reach |
| **Deploy** | Get your code built and running there |
| **Build** | Turn source code into something runnable (`dist/`, a `.jar`) |
| **Static files** | Files served as-is (HTML, CSS, JavaScript) |
| **Frontend / backend / database** | The screens in the browser / the server program / the stored data |
| **Managed service** | The provider runs and backs it up for you |
| **Self-managed** | You run and maintain it yourself |
| **Region / latency** | Where the servers are / how long a round trip takes |
| **CDN** | Servers worldwide that serve your static files from nearby |
| **HTTPS / certificate** | Encrypted connection / proof the site is genuine |
| **Domain / DNS** | The site's name / the system that turns names into addresses |
| **Environment variable** | A setting supplied outside the code, often a secret |
| **Free tier** | The no-cost allowance, usually with limits |
| **Cold start** | The delay when an idle program has to start again |
| **Sleep / spin-down** | A host stops an idle app to save resources |
| **Scale to zero** | The service runs nothing when idle |
| **Always-on** | The program keeps running all the time |
| **Docker image / container** | A sealed package of your program and its needs / a running copy of it |
| **Docker Compose** | A file that starts several containers together |
| **VPS** | A rented virtual computer you control |
| **PaaS** | A platform that builds and runs your code for you |
| **Serverless / function** | Code that runs only when a request arrives |
| **Daemon** | A background process that runs continuously |
| **CI / CD** | Auto-checking code on each change / auto-deploying it |
| **Preview deployment** | A temporary copy of the app for one pull request |
| **Rollback** | Going back to the previous working deployment |
| **Tunnel** | A public URL that forwards to a program on your laptop |
| **Reverse proxy** | A server that forwards requests to other servers |
| **Mixed content** | An HTTPS page calling an HTTP address, which browsers block |
| **Origin / CORS** | The site's identity (protocol, domain, port) / the server's guest list of allowed origins |
| **Preflight** | The browser's "may I?" request sent before some cross-origin calls |
| **IPv4 / IPv6** | The two kinds of internet address. Some networks only support IPv4 |
| **Connection pooler** | A middleman that shares a few database connections among many clients |
| **Session vs transaction mode** | Pooler modes: a connection kept per client / a connection lent per transaction |
| **JDBC** | The Java way of talking to a database |
| **Flyway migration** | A numbered SQL file that changes the database once, in order |
| **Health check** | A URL the platform calls to see if the app is alive (`/actuator/health`) |
| **Logs** | The app's printed output, found in the host's dashboard |
| **Egress / bandwidth** | Data sent out of the provider's servers |
| **Overage / spend limit** | Charges beyond the free allowance / a cap that stops them |
| **Pause** | The provider stops a free project after inactivity (Supabase, Amplify Basic backends) |

---

## 12. Deployment log (append-only)

Add one row per attempt, newest at the bottom. Include provider, URLs (not secrets), limits hit and what you would do differently.

| Date | Stage | What we did | Result | Provider and URL | Limits hit / surprises | Next |
|---|---|---|---|---|---|---|
| 12 Dec 2026 | 0 | Researched options and locked the staged plan (D43) | Plan locked | n/a | n/a | Stage 1 until M1, then S5b |

---

## 13. Sources (researched 11 Dec 2026)

- AWS, "Reintroducing AWS Amplify for web apps": https://aws.amazon.com/about-aws/whats-new/2026/11/reintroducing-aws-amplify-for-web-apps (V)
- Amplify coverage: The New Stack https://thenewstack.io/?p=22845039, InfoQ https://infoq.com/news/2026/12/aws-amplify-relaunch-postgres, The Register https://www.theregister.com/a/5313574, a hands-on summary https://dev.to/damogallagher/aws-amplify-reintroduced-hosting-postgres-and-auth-on-one-plan-49f9 (S)
- Amplify backend database connection docs on docs.aws.amazon.com (V; add the exact URL when re-checked)
- Vercel documentation: the Hobby plan page, the Container runtime page and the "Functions, containers and Daemons" guide on vercel.com (V; add exact URLs when re-checked)
- Supabase pricing https://supabase.com/pricing and connection docs https://supabase.com/docs/guides/database/connecting-to-postgres (V)
- Neon free plan FAQ https://neon.com/faqs/managed-postgres-databases-free-tier (V)
- AWS App Runner availability change https://docs.aws.amazon.com/ja_jp/apprunner/latest/dg/apprunner-availability-change.html (V)
- Free-hosting comparisons (S): https://snapdeploy.dev/blog/free-cloud-deployment-platforms-2026-comparison, https://snapdeploy.dev/state-of-free-hosting, https://gregale.dev/articles/free-backend-hosting-tiers-compared, https://dev.to/octave_nkurunziza_afb0512/free-tier-hosting-for-side-projects-in-2026-real-limits-6ab
- Hackathon guides (S): https://lablab.ai/guide/how-to-win-an-ai-hackathon, https://www.mlh.com/how-to-win-a-hackathon, https://angelhack.com/blog/hackathon-tips-for-winners/, https://dev.to/ajeetraina/top-5-tips-to-win-the-futurestack-genai-hackathon-2pgg

---

## 14. Open questions and unverified items

- Does the event require or reward a public demo URL? Ask the PS01 coordinator.
- Does Amplify build a Vite app from the `frontend/` subfolder of a monorepo? (S5b)
- Does Chrome on the demo phone prompt when a hosted page calls a local backend through `adb reverse`? (S5b)
- Current Netlify, GitHub Pages and Cloudflare Pages limits (not researched).
- Supabase and Neon regions available for India, and their behaviour from Spring Boot (S5c).
- Current free-tier rules for Render, Railway, Fly.io, Koyeb, Cloud Run and Oracle. Sources disagree, so read each provider's own page.
- Student credits or offers for a VPS (not researched).
- Exact Vercel documentation URLs and Amplify docs URLs for section 13.