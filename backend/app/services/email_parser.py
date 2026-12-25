import json
import re
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from typing import Any, Literal, Optional

from app.config import Settings
from app.models import EmailIngestItem, TaskCategory, TaskCreate, TaskUrgency

VALID_CATEGORIES: set[str] = {"College", "Hackathon", "Course", "Personal", "Work"}
VALID_URGENCIES: set[str] = {"low", "medium", "high", "critical"}

SYSTEM_PROMPT = """You are Har Pal's email deadline extraction engine.
Given an email (sender, subject, body, reference UTC timestamp), extract actionable deadlines,
assignments, hackathons, courses, exams, meetings, or urgent events.

Return ONLY a valid JSON array of objects (no markdown fences) with these exact keys:
- title (string, concise, max 80 chars)
- category ("College" | "Hackathon" | "Course" | "Personal" | "Work")
- due_at (ISO-8601 UTC timestamp string)
- urgency ("low" | "medium" | "high" | "critical")
- summary (string, 1 short sentence)

If no actionable deadline or task exists in the email, return [].
"""


@dataclass
class ParseResult:
    tasks: list[TaskCreate]
    parser_used: Literal["gemini", "heuristic"]
    warning: Optional[str] = None


class EmailParserService:
    """Parses emails via Gemini using the caller-provided X-Gemini-Api-Key header,
    with safe fallback to heuristic parsing if the key is missing or invalid.
    """

    def __init__(self, settings: Settings) -> None:
        self._settings = settings

    async def parse_email(
        self,
        email: EmailIngestItem,
        email_id: str,
        api_key: Optional[str] = None,
    ) -> ParseResult:
        ref_time = email.received_at or datetime.now(timezone.utc)
        cleaned_key = (api_key or "").strip()

        if not cleaned_key:
            return ParseResult(
                tasks=self._parse_with_heuristics(email, ref_time, email_id),
                parser_used="heuristic",
                warning="Missing X-Gemini-Api-Key header; used heuristic fallback parser.",
            )

        gemini_tasks, error_msg = await self._parse_with_gemini(
            email=email,
            ref_time=ref_time,
            email_id=email_id,
            api_key=cleaned_key,
        )
        if gemini_tasks is not None:
            return ParseResult(tasks=gemini_tasks, parser_used="gemini")

        return ParseResult(
            tasks=self._parse_with_heuristics(email, ref_time, email_id),
            parser_used="heuristic",
            warning=error_msg or "Invalid X-Gemini-Api-Key or Gemini request failed; used heuristic fallback parser.",
        )

    async def _parse_with_gemini(
        self,
        email: EmailIngestItem,
        ref_time: datetime,
        email_id: str,
        api_key: str,
    ) -> tuple[list[TaskCreate] | None, Optional[str]]:
        try:
            from google import genai

            client = genai.Client(api_key=api_key)
            prompt = (
                f"{SYSTEM_PROMPT}\n\n"
                f"Reference UTC time: {ref_time.isoformat()}\n"
                f"Sender: {email.sender}\n"
                f"Subject: {email.subject}\n"
                f"Body:\n{email.body}"
            )
            response = client.models.generate_content(
                model=self._settings.gemini_model,
                contents=prompt,
            )
            raw_text = (response.text or "").strip()
            raw_text = re.sub(r"^```(?:json)?\s*", "", raw_text)
            raw_text = re.sub(r"\s*```$", "", raw_text)
            items: Any = json.loads(raw_text)
            if not isinstance(items, list):
                return [], None

            tasks: list[TaskCreate] = []
            for item in items:
                if not isinstance(item, dict) or not item.get("title"):
                    continue
                cat = item.get("category", "Personal")
                if cat not in VALID_CATEGORIES:
                    cat = "Personal"
                urg = item.get("urgency", "medium")
                if urg not in VALID_URGENCIES:
                    urg = "medium"
                due_raw = str(item.get("due_at", "")).replace("Z", "+00:00")
                try:
                    due_at = datetime.fromisoformat(due_raw)
                    if due_at.tzinfo is None:
                        due_at = due_at.replace(tzinfo=timezone.utc)
                except ValueError:
                    due_at = ref_time + timedelta(days=1)

                tasks.append(
                    TaskCreate(
                        email_id=email_id,
                        title=str(item["title"])[:180],
                        category=cat,  # type: ignore[arg-type]
                        due_at=due_at,
                        urgency=urg,  # type: ignore[arg-type]
                        summary=str(item.get("summary", ""))[:240],
                    )
                )
            return tasks, None
        except Exception as exc:
            err_text = str(exc)
            if any(token in err_text.lower() for token in ("api key", "api_key", "unauthorized", "permission", "401", "403", "invalid")):
                return None, "Invalid X-Gemini-Api-Key header; used heuristic fallback parser."
            return None, f"Gemini parsing failed ({type(exc).__name__}); used heuristic fallback parser."

    def _parse_with_heuristics(
        self, email: EmailIngestItem, ref_time: datetime, email_id: str
    ) -> list[TaskCreate]:
        combined = f"{email.subject}\n{email.body}".lower()
        keywords = ("deadline", "due", "submit", "submission", "register", "exam", "quiz", "urgent", "tomorrow")
        if not any(kw in combined for kw in keywords):
            return []

        category: TaskCategory = "Personal"
        if any(k in combined for k in ("hackathon", "devpost", "devfolio", "team")):
            category = "Hackathon"
        elif any(k in combined for k in ("course", "aws", "coursera", "udemy", "assignment", "module")):
            category = "Course"
        elif any(k in combined for k in ("college", "semester", "exam", "lab", "faculty", "report")):
            category = "College"
        elif any(k in combined for k in ("meeting", "client", "sprint", "deploy", "standup")):
            category = "Work"

        urgency: TaskUrgency = "high" if any(k in combined for k in ("urgent", "today", "asap", "hours")) else "medium"

        hours_match = re.search(r"in\s+(\d+)\s*hour", combined)
        if hours_match:
            due_at = ref_time + timedelta(hours=int(hours_match.group(1)))
            urgency = "critical"
        elif "today" in combined or "tonight" in combined:
            due_at = ref_time + timedelta(hours=6)
            urgency = "critical"
        elif "tomorrow" in combined:
            due_at = ref_time + timedelta(days=1)
        else:
            due_at = ref_time + timedelta(days=2)

        title = (email.subject or "Follow up from email").strip()[:80]
        summary = email.body.strip().replace("\n", " ")[:160]
        return [
            TaskCreate(
                email_id=email_id,
                title=title,
                category=category,
                due_at=due_at,
                urgency=urgency,
                summary=summary,
            )
        ]
