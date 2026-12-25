from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import patch

from fastapi.testclient import TestClient

from app.config import Settings
from app.main import create_app


def _client() -> TestClient:
    test_settings = Settings(
        _env_file=None,
        supabase_url="",
        supabase_service_role_key="",
    )
    return TestClient(create_app(settings_override=test_settings))


def test_health_ok():
    with _client() as client:
        resp = client.get("/health")
        assert resp.status_code == 200
        body = resp.json()
        assert body["status"] == "ok"
        assert body["service"] == "har-pal-backend"


def test_clean_empty_onboarding_no_seeded_tasks():
    with _client() as client:
        tasks_resp = client.get("/api/tasks")
        assert tasks_resp.status_code == 200
        assert tasks_resp.json() == []
        next_resp = client.get("/api/tasks/next-deadline")
        assert next_resp.status_code == 200
        assert next_resp.json() is None


def test_tasks_crud_and_mark_done_and_snooze():
    with _client() as client:
        due = (datetime.now(timezone.utc) + timedelta(hours=4)).isoformat()
        create_resp = client.post(
            "/api/tasks",
            json={
                "title": "Submit Compiler Lab",
                "category": "College",
                "due_at": due,
                "urgency": "high",
                "summary": "Upload source code and output PDF.",
            },
        )
        assert create_resp.status_code == 201
        task_id = create_resp.json()["id"]

        next_resp = client.get("/api/tasks/next-deadline")
        assert next_resp.status_code == 200
        assert next_resp.json() is not None

        snooze_resp = client.post(f"/api/tasks/{task_id}/snooze", json={"minutes": 20})
        assert snooze_resp.status_code == 200
        assert snooze_resp.json()["snoozed_until"] is not None

        done_resp = client.post(f"/api/tasks/{task_id}/complete")
        assert done_resp.status_code == 200
        assert done_resp.json()["is_completed"] is True
        assert done_resp.json()["completed_at"] is not None

        del_resp = client.delete(f"/api/tasks/{task_id}")
        assert del_resp.status_code == 204


def test_email_ingest_missing_header_falls_back_to_heuristic():
    with _client() as client:
        resp = client.post(
            "/api/emails/ingest",
            json={
                "emails": [
                    {
                        "sender": "team@hackindia.org",
                        "subject": "Urgent: Hackathon submission deadline in 3 hours",
                        "body": "Please submit your GitHub repo and demo video before the deadline.",
                    }
                ]
            },
        )
        assert resp.status_code == 200
        body = resp.json()
        assert body["ingested_count"] == 1
        assert body["parser_used"] == "heuristic"
        assert "X-Gemini-Api-Key" in (body["warning"] or "")
        assert len(body["extracted_tasks"]) == 1
        assert body["extracted_tasks"][0]["category"] == "Hackathon"


def test_email_ingest_invalid_header_falls_back_without_crashing():
    class FailingClient:
        def __init__(self, api_key: str) -> None:
            self.models = self

        def generate_content(self, model: str, contents: str):
            raise RuntimeError("403 API key not valid")

    with patch("google.genai.Client", FailingClient):
        with _client() as client:
            resp = client.post(
                "/api/emails/ingest",
                headers={"X-Gemini-Api-Key": "bad-key-123"},
                json={
                    "emails": [
                        {
                            "sender": "prof@college.edu",
                            "subject": "Assignment deadline tomorrow",
                            "body": "Please submit your OS lab report tomorrow.",
                        }
                    ]
                },
            )
            assert resp.status_code == 200
            body = resp.json()
            assert body["parser_used"] == "heuristic"
            assert "Invalid X-Gemini-Api-Key" in (body["warning"] or "")
            assert len(body["extracted_tasks"]) == 1


def test_email_ingest_forwards_header_key_to_gemini():
    captured: dict[str, str] = {}

    class FakeModels:
        def generate_content(self, model: str, contents: str):
            captured["model"] = model
            return SimpleNamespace(
                text='[{"title":"AI Quiz","category":"Course","due_at":"2026-12-26T10:00:00Z","urgency":"high","summary":"Complete quiz before morning."}]'
            )

    class FakeClient:
        def __init__(self, api_key: str) -> None:
            captured["api_key"] = api_key
            self.models = FakeModels()

    with patch("google.genai.Client", FakeClient):
        with _client() as client:
            resp = client.post(
                "/api/emails/ingest",
                headers={"X-Gemini-Api-Key": "user-provided-key-xyz"},
                json={
                    "emails": [
                        {
                            "sender": "noreply@course.edu",
                            "subject": "Upcoming AI Quiz",
                            "body": "Quiz closes tomorrow at 10 AM UTC.",
                        }
                    ]
                },
            )
            assert resp.status_code == 200
            body = resp.json()
            assert captured["api_key"] == "user-provided-key-xyz"
            assert body["parser_used"] == "gemini"
            assert body["warning"] is None
            assert body["extracted_tasks"][0]["title"] == "AI Quiz"


def test_custom_assistant_name_settings_and_default():
    with _client() as client:
        # Blank name defaults to Har Pal
        blank_resp = client.post(
            "/api/assistant/settings",
            json={
                "device_id": "device-1",
                "assistant_name": "   ",
                "language": "Hinglish",
            },
        )
        assert blank_resp.status_code == 200
        assert blank_resp.json()["assistant_name"] == "Har Pal"

        # Custom name saved and returned by context endpoint
        custom_resp = client.post(
            "/api/assistant/settings",
            json={
                "device_id": "device-2",
                "assistant_name": "Jarvis",
                "language": "English",
            },
        )
        assert custom_resp.status_code == 200
        assert custom_resp.json()["assistant_name"] == "Jarvis"

        ctx_resp = client.get("/api/assistant/context", params={"device_id": "device-2"})
        assert ctx_resp.status_code == 200
        ctx = ctx_resp.json()
        assert ctx["assistant_name"] == "Jarvis"
        assert ctx["language"] == "English"
        assert "No pending deadlines" in ctx["context_summary"]


def test_email_list_summarize_and_reply_draft_headers():
    captured_keys: list[str] = []

    class FakeModels:
        def generate_content(self, model: str, contents: str):
            if "summarizer" in contents:
                return SimpleNamespace(
                    text='{"digest":"1 urgent email","summaries":[{"sender":"a@b.com","subject":"Lab Due","summary":"Submit lab tonight.","urgency":"critical","key_points":["Tonight"]}]}'
                )
            return SimpleNamespace(text="Hi, I will submit the lab tonight. Thanks!")

    class FakeClient:
        def __init__(self, api_key: str) -> None:
            captured_keys.append(api_key)
            self.models = FakeModels()

    with _client() as client:
        # Ingest one email first (no header -> heuristic fallback)
        ing = client.post(
            "/api/emails/ingest",
            json={"emails": [{"sender": "a@b.com", "subject": "Lab Due", "body": "Submit today."}]},
        )
        assert ing.status_code == 200
        listed = client.get("/api/emails")
        assert listed.status_code == 200
        assert len(listed.json()) == 1

        # Summarize without header falls back cleanly
        sum_no_key = client.post(
            "/api/emails/summarize",
            json={"emails": [{"sender": "a@b.com", "subject": "Lab Due", "body": "Submit today."}]},
        )
        assert sum_no_key.status_code == 200
        assert sum_no_key.json()["parser_used"] == "heuristic"
        assert "X-Gemini-Api-Key" in (sum_no_key.json()["warning"] or "")

        # Reply draft without header falls back cleanly and requires approval
        rep_no_key = client.post(
            "/api/emails/reply-draft",
            json={"sender": "a@b.com", "subject": "Lab Due", "body": "Submit today."},
        )
        assert rep_no_key.status_code == 200
        assert rep_no_key.json()["requires_approval"] is True
        assert rep_no_key.json()["parser_used"] == "heuristic"

        # With header -> forwards user key to Gemini
        with patch("google.genai.Client", FakeClient):
            sum_ok = client.post(
                "/api/emails/summarize",
                headers={"X-Gemini-Api-Key": "user-key-email"},
                json={"emails": [{"sender": "a@b.com", "subject": "Lab Due", "body": "Submit today."}]},
            )
            assert sum_ok.status_code == 200
            assert sum_ok.json()["parser_used"] == "gemini"
            assert sum_ok.json()["digest"] == "1 urgent email"

            rep_ok = client.post(
                "/api/emails/reply-draft",
                headers={"X-Gemini-Api-Key": "user-key-email"},
                json={"sender": "a@b.com", "subject": "Lab Due", "body": "Submit today."},
            )
            assert rep_ok.status_code == 200
            assert rep_ok.json()["parser_used"] == "gemini"
            assert rep_ok.json()["requires_approval"] is True
            assert captured_keys == ["user-key-email", "user-key-email"]


def test_live_search_grounding_endpoint():
    with _client() as client:
        # Missing header returns clear warning without crashing
        missing = client.post("/api/assistant/search", json={"query": "weather in Delhi"})
        assert missing.status_code == 200
        assert missing.json()["grounded"] is False
        assert "X-Gemini-Api-Key" in (missing.json()["warning"] or "")

    captured: dict[str, str] = {}

    class FakeModels:
        def generate_content(self, model: str, contents: str, config=None):
            captured["model"] = model
            return SimpleNamespace(
                text="Delhi is 22°C and clear today.",
                candidates=[
                    SimpleNamespace(
                        grounding_metadata=SimpleNamespace(
                            grounding_chunks=[
                                SimpleNamespace(
                                    web=SimpleNamespace(title="Weather", uri="https://weather.example.com")
                                )
                            ]
                        )
                    )
                ],
            )

    class FakeClient:
        def __init__(self, api_key: str) -> None:
            captured["api_key"] = api_key
            self.models = FakeModels()

    with patch("google.genai.Client", FakeClient):
        with _client() as client:
            ok = client.post(
                "/api/assistant/search",
                headers={"X-Gemini-Api-Key": "user-search-key"},
                json={"query": "weather in Delhi", "language": "English"},
            )
            assert ok.status_code == 200
            body = ok.json()
            assert captured["api_key"] == "user-search-key"
            assert body["grounded"] is True
            assert len(body["sources"]) == 1
            assert body["sources"][0]["url"] == "https://weather.example.com"


def test_daily_briefing_endpoint():
    with _client() as client:
        missing = client.post(
            "/api/assistant/briefing",
            json={
                "mode": "morning",
                "assistant_name": "Jarvis",
                "unread_notifications": [
                    {"source": "WhatsApp", "sender": "Mom", "preview": "Call me when free", "is_urgent": True}
                ],
                "missed_calls": ["Dad"],
            },
        )
        assert missing.status_code == 200
        body = missing.json()
        assert body["parser_used"] == "heuristic"
        assert body["urgent_notifications_count"] == 1
        assert body["missed_calls_count"] == 1
        assert "Jarvis" in body["briefing"]

    captured: dict[str, str] = {}

    class FakeModels:
        def generate_content(self, model: str, contents: str):
            return SimpleNamespace(text="Good evening! Everything is on track.")

    class FakeClient:
        def __init__(self, api_key: str) -> None:
            captured["api_key"] = api_key
            self.models = FakeModels()

    with patch("google.genai.Client", FakeClient):
        with _client() as client:
            ok = client.post(
                "/api/assistant/briefing",
                headers={"X-Gemini-Api-Key": "user-briefing-key"},
                json={"mode": "evening", "language": "English"},
            )
            assert ok.status_code == 200
            assert captured["api_key"] == "user-briefing-key"
            assert ok.json()["parser_used"] == "gemini"


def test_document_summarize_endpoint():
    with _client() as client:
        missing = client.post(
            "/api/documents/summarize",
            json={
                "filename": "syllabus.txt",
                "mime_type": "text/plain",
                "text_content": "Midterm exam deadline is Friday. Submit assignment report.",
            },
        )
        assert missing.status_code == 200
        body = missing.json()
        assert body["parser_used"] == "heuristic"
        assert "X-Gemini-Api-Key" in (body["warning"] or "")
        assert len(body["extracted_deadlines"]) >= 1

    captured: dict[str, str] = {}

    class FakeModels:
        def generate_content(self, model: str, contents):
            return SimpleNamespace(
                text='{"summary":"Exam on Friday","key_points":["Bring ID"],"extracted_deadlines":[{"title":"Midterm Exam","due_hint":"Friday","category":"College"}]}'
            )

    class FakeClient:
        def __init__(self, api_key: str) -> None:
            captured["api_key"] = api_key
            self.models = FakeModels()

    with patch("google.genai.Client", FakeClient):
        with _client() as client:
            ok = client.post(
                "/api/documents/summarize",
                headers={"X-Gemini-Api-Key": "user-doc-key"},
                json={
                    "filename": "exam.pdf",
                    "mime_type": "application/pdf",
                    "text_content": "Exam details...",
                },
            )
            assert ok.status_code == 200
            assert captured["api_key"] == "user-doc-key"
            assert ok.json()["parser_used"] == "gemini"
            assert ok.json()["extracted_deadlines"][0]["title"] == "Midterm Exam"
