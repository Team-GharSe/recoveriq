# AGENTS.md — rules for any contributor (human or AI)

## Project snapshot
<name> — <one-line pitch>. Mode: <FULL|HACKATHON>. Stack: <frontend / backend / DB / AI vendor>.
Source of truth: docs/01-system-design/ and docs/03-api/openapi.yaml. If code and docs disagree, the docs win until a change request updates them.

## Conventions (frozen — see docs/02-decisions.md)
- JSON naming: <camelCase|snake_case> everywhere. Timestamps: UTC ISO-8601. Money: <integer minor units>. IDs: <type>.
- Every response uses the standard envelope; errors use the shared exceptions and stable `code`s.
- Get the logged-in user from <mechanism>; roles: <list>. Check ownership on the server; never trust ids/roles from the client.
- Secrets only in env; never commit keys/passwords. Config via profiles; default profile is safe.

## Workflow
- One branch per slice (`feature/<slice>`), PR into `main`, no direct pushes.
- Don't edit frozen migrations/contracts; ask for a change request.
- Keep edits to shared files (security config, global exception handler) tiny.
- Don't touch `_old/` or generated folders.

## Commands
run: <cmd> · test: <cmd> · smoke: scripts/<name>.sh · lint: <cmd> · seed (dev only): <cmd>

## Definition of Done (per slice)
Runs from a clean clone · smoke script passes · tests for the hard parts · matches contract · no console/log errors · STATUS.md updated · PR uses the template.

## AI-assisted work rules
- State which files you need before coding; say where each code block goes (path + new/replace/edit).
- Small diffs; no unrequested refactors; end every step with run/verify commands.