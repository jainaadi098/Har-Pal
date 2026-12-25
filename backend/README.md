# Har Pal — FastAPI + Supabase Backend

FastAPI service powering email deadline extraction (Gemini), Supabase PostgreSQL task storage, and Gemini Live call context.

## Quick Start

```powershell
cd backend
python -m pip install -r requirements.txt
Copy-Item .env.example .env   # Fill in SUPABASE_* (no backend GEMINI_API_KEY required)
uvicorn app.main:app --reload --host 0.0.0.0 --port 8000
```

> When `SUPABASE_URL` / `SUPABASE_SERVICE_ROLE_KEY` are left empty, the API runs smoothly with an in-memory seeded task store so the Android app can be tested immediately.
> All Gemini email parsing requests use the user's API key passed per request via the `X-Gemini-Api-Key` HTTP header (falling back safely to heuristic parsing with a `warning` field if missing or invalid).

## Supabase Setup

Run [supabase/schema.sql](supabase/schema.sql) inside your Supabase project's **SQL Editor** to create the `emails`, `tasks`, and `user_settings` tables.

## Key Endpoints

- `GET /health` — Health & storage mode check
- `GET /api/tasks` — List deadlines/tasks (`?include_completed=true|false`)
- `GET /api/tasks/next-deadline` — Return the most urgent upcoming task
- `POST /api/tasks` — Create a task
- `PATCH /api/tasks/{task_id}` — Update task fields or completion status
- `POST /api/tasks/{task_id}/complete` — Mark task done (called by `mark_task_done` Gemini tool)
- `POST /api/tasks/{task_id}/snooze` — Record snoozed reminder time (called alongside `snooze_call`)
- `DELETE /api/tasks/{task_id}` — Delete a task
- `POST /api/emails/ingest` — Parse raw emails via Gemini using `X-Gemini-Api-Key` header (with heuristic fallback) and store extracted tasks
- `GET /api/assistant/context` — Fetch upcoming deadline context + saved assistant name
- `POST /api/assistant/settings` — Sync per-user assistant name, language, and quiet hours

## Run Tests

```powershell
cd backend
pytest -v
```
