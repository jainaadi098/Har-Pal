from datetime import datetime, timedelta, timezone
from typing import Any, Optional
from uuid import uuid4

import httpx

from app.config import Settings
from app.models import DeviceSettingsSync, Task, TaskCreate, TaskUpdate


def _utc_now() -> datetime:
    return datetime.now(timezone.utc)


def _seed_demo_tasks() -> list[dict[str, Any]]:
    now = _utc_now()
    samples = [
        {
            "title": "AWS Academy Submission",
            "category": "Course",
            "due_at": (now + timedelta(hours=2)).isoformat(),
            "urgency": "critical",
            "summary": "Submit final lab module and architecture diagram.",
        },
        {
            "title": "Project Report",
            "category": "College",
            "due_at": (now + timedelta(days=1, hours=3)).isoformat(),
            "urgency": "high",
            "summary": "Upload formatted PDF report on the college portal.",
        },
        {
            "title": "Register for Hackathon",
            "category": "Hackathon",
            "due_at": (now + timedelta(days=2, hours=10)).isoformat(),
            "urgency": "high",
            "summary": "Complete team registration before midnight.",
        },
        {
            "title": "Complete DSA Practice",
            "category": "Course",
            "due_at": (now + timedelta(days=3, hours=6)).isoformat(),
            "urgency": "medium",
            "summary": "Solve 5 dynamic programming problems.",
        },
        {
            "title": "Family Call",
            "category": "Personal",
            "due_at": (now + timedelta(days=4, hours=4)).isoformat(),
            "urgency": "low",
            "summary": "Evening catch-up call with family.",
        },
    ]
    rows: list[dict[str, Any]] = []
    iso_now = now.isoformat()
    for item in samples:
        rows.append(
            {
                "id": str(uuid4()),
                "email_id": None,
                "title": item["title"],
                "category": item["category"],
                "due_at": item["due_at"],
                "urgency": item["urgency"],
                "summary": item["summary"],
                "is_completed": False,
                "completed_at": None,
                "snoozed_until": None,
                "created_at": iso_now,
                "updated_at": iso_now,
            }
        )
    return rows


class SupabaseStore:
    """Async Supabase PostgREST repository with in-memory fallback for local dev."""

    def __init__(self, settings: Settings) -> None:
        self._settings = settings
        self._tasks: list[dict[str, Any]] = _seed_demo_tasks()
        self._emails: list[dict[str, Any]] = []
        self._user_settings: dict[str, dict[str, Any]] = {}

    @property
    def mode(self) -> str:
        return "supabase" if self._settings.supabase_enabled else "in_memory"

    def _headers(self, prefer: str = "return=representation") -> dict[str, str]:
        key = self._settings.supabase_service_role_key
        return {
            "apikey": key,
            "Authorization": f"Bearer {key}",
            "Content-Type": "application/json",
            "Prefer": prefer,
        }

    def _rest_url(self, table: str) -> str:
        return f"{self._settings.supabase_url.rstrip('/')}/rest/v1/{table}"

    async def list_tasks(self, include_completed: bool = True) -> list[Task]:
        if self._settings.supabase_enabled:
            params: dict[str, str] = {"select": "*", "order": "due_at.asc"}
            if not include_completed:
                params["is_completed"] = "eq.false"
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.get(
                    self._rest_url("tasks"), headers=self._headers(), params=params
                )
                resp.raise_for_status()
                return [Task.model_validate(row) for row in resp.json()]

        items = self._tasks
        if not include_completed:
            items = [row for row in items if not row.get("is_completed", False)]
        ordered = sorted(items, key=lambda r: r["due_at"])
        return [Task.model_validate(row) for row in ordered]

    async def get_task(self, task_id: str) -> Optional[Task]:
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.get(
                    self._rest_url("tasks"),
                    headers=self._headers(),
                    params={"select": "*", "id": f"eq.{task_id}", "limit": "1"},
                )
                resp.raise_for_status()
                rows = resp.json()
                return Task.model_validate(rows[0]) if rows else None

        for row in self._tasks:
            if row["id"] == task_id:
                return Task.model_validate(row)
        return None

    async def create_task(self, payload: TaskCreate) -> Task:
        now_iso = _utc_now().isoformat()
        row = {
            "id": str(uuid4()),
            "email_id": payload.email_id,
            "title": payload.title,
            "category": payload.category,
            "due_at": payload.due_at.isoformat(),
            "urgency": payload.urgency,
            "summary": payload.summary,
            "is_completed": False,
            "completed_at": None,
            "snoozed_until": None,
            "created_at": now_iso,
            "updated_at": now_iso,
        }
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.post(
                    self._rest_url("tasks"),
                    headers=self._headers(),
                    json=row,
                )
                resp.raise_for_status()
                return Task.model_validate(resp.json()[0])

        self._tasks.append(row)
        return Task.model_validate(row)

    async def update_task(self, task_id: str, patch: TaskUpdate) -> Optional[Task]:
        data: dict[str, Any] = patch.model_dump(exclude_none=True)
        if "due_at" in data:
            data["due_at"] = patch.due_at.isoformat() if patch.due_at else None
        if "snoozed_until" in data:
            data["snoozed_until"] = (
                patch.snoozed_until.isoformat() if patch.snoozed_until else None
            )
        if data.get("is_completed") is True:
            data["completed_at"] = _utc_now().isoformat()
        elif data.get("is_completed") is False:
            data["completed_at"] = None
        data["updated_at"] = _utc_now().isoformat()

        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.patch(
                    self._rest_url("tasks"),
                    headers=self._headers(),
                    params={"id": f"eq.{task_id}"},
                    json=data,
                )
                resp.raise_for_status()
                rows = resp.json()
                return Task.model_validate(rows[0]) if rows else None

        for row in self._tasks:
            if row["id"] == task_id:
                row.update(data)
                return Task.model_validate(row)
        return None

    async def delete_task(self, task_id: str) -> bool:
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.delete(
                    self._rest_url("tasks"),
                    headers=self._headers(),
                    params={"id": f"eq.{task_id}"},
                )
                resp.raise_for_status()
                return bool(resp.json())

        before = len(self._tasks)
        self._tasks = [row for row in self._tasks if row["id"] != task_id]
        return len(self._tasks) < before

    async def save_email(
        self, sender: str, subject: str, body: str, received_at: Optional[datetime], parsed: bool
    ) -> dict[str, Any]:
        row = {
            "id": str(uuid4()),
            "sender": sender,
            "subject": subject,
            "body": body,
            "received_at": (received_at or _utc_now()).isoformat(),
            "parsed": parsed,
            "created_at": _utc_now().isoformat(),
        }
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.post(
                    self._rest_url("emails"),
                    headers=self._headers(),
                    json=row,
                )
                resp.raise_for_status()
                return resp.json()[0]

        self._emails.append(row)
        return row

    async def upsert_user_settings(self, settings_payload: DeviceSettingsSync) -> dict[str, Any]:
        row = settings_payload.model_dump()
        row["updated_at"] = _utc_now().isoformat()
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.post(
                    self._rest_url("user_settings"),
                    headers=self._headers(
                        prefer="resolution=merge-duplicates,return=representation"
                    ),
                    json=row,
                )
                resp.raise_for_status()
                return resp.json()[0]

        self._user_settings[settings_payload.device_id] = row
        return row

    async def get_user_settings(self, device_id: str) -> Optional[dict[str, Any]]:
        if self._settings.supabase_enabled:
            async with httpx.AsyncClient(timeout=15.0) as client:
                resp = await client.get(
                    self._rest_url("user_settings"),
                    headers=self._headers(),
                    params={"select": "*", "device_id": f"eq.{device_id}", "limit": "1"},
                )
                resp.raise_for_status()
                rows = resp.json()
                return rows[0] if rows else None

        return self._user_settings.get(device_id)
