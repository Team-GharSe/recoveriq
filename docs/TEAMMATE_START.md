# TEAM QUICK START — one page

**Your job:** take one task → get working code with an AI → open a pull request (PR). Nothing else to manage.

## Steps for every task
1. **Make a branch:** `git checkout -b feature/<task-name>`
3. If the AI asks for files, **paste each file completely** (open it, copy everything).
4. The AI replies with code and file paths. Create or change files **exactly as labeled** (NEW FILE / REPLACE WHOLE FILE / EDIT).
5. **Run the commands** the AI gives you. If something fails, copy the **full error text** and paste it back in the same chat.
6. When it does what the task's "Acceptance criteria" say: `git add . && git commit -m "T-007 <short message>"`, push, open a PR, fill in the template boxes, and tag Sanskar.
7. Sanskar reviews and merges. Then you get your next task pack.

## 5 rules
- **Don't change API paths, field names or database tables.** If something doesn't fit, message Meet with *what* and *why*.
- **One task = one chat.** New task → new chat → new pack.
- **Never paste passwords or keys** into the AI or the repo. Use your local `.env`.
- **Keep changes small.** Don't rewrite files you weren't asked to touch.
- **Stuck more than 30 minutes?** Post in the team chat: what you tried + the exact error.

## Handy prompts
- Something doesn't work: *"Here is the exact error: … Give me the top 3 likely causes and one quick check for each. Don't rewrite unrelated code."*
- To understand your code: *"Explain this file line by line, so I can explain it to judges."*
- Before you open the PR: *"Check my changes for missing validation, security problems and anything that breaks the task's acceptance criteria."*

---