from typing import Optional

from fastapi import APIRouter, Header, Query, Request

from app.models import (
    CallContextResponse,
    DailyBriefingRequest,
    DailyBriefingResponse,
    DeviceSettingsSync,
    LanguageOption,
    LiveSearchRequest,
    LiveSearchResponse,
)

router = APIRouter(prefix="/api/assistant", tags=["assistant"])


@router.get("/context", response_model=CallContextResponse)
async def get_call_context(
    request: Request,
    device_id: str | None = Query(default=None),
    assistant_name: str | None = Query(default=None),
    language: LanguageOption = Query(default="Hinglish"),
) -> CallContextResponse:
    """Returns upcoming task context and resolved assistant name for Gemini Live calls."""
    store = request.app.state.store
    settings = request.app.state.settings

    resolved_name = (assistant_name or "").strip()
    resolved_lang: LanguageOption = language

    if device_id:
        saved = await store.get_user_settings(device_id)
        if saved:
            if not resolved_name:
                resolved_name = str(saved.get("assistant_name", "")).strip()
            saved_lang = saved.get("language")
            if saved_lang in ("Hinglish", "Hindi", "English"):
                resolved_lang = saved_lang

    if not resolved_name:
        resolved_name = settings.default_assistant_name

    upcoming = await store.list_tasks(include_completed=False)
    next_deadline = upcoming[0] if upcoming else None

    if upcoming:
        lines = [
            f"- [{t.id}] {t.title} ({t.category}, due {t.due_at.isoformat()}, urgency={t.urgency})"
            for t in upcoming[:6]
        ]
        summary = "Upcoming deadlines:\n" + "\n".join(lines)
    else:
        summary = "No pending deadlines right now."

    return CallContextResponse(
        assistant_name=resolved_name,
        language=resolved_lang,
        next_deadline=next_deadline,
        upcoming_tasks=upcoming[:10],
        context_summary=summary,
    )


@router.post("/settings")
async def sync_device_settings(payload: DeviceSettingsSync, request: Request) -> dict:
    """Stores per-user assistant name, language, and alert schedule preferences."""
    store = request.app.state.store
    return await store.upsert_user_settings(payload)


@router.post("/search", response_model=LiveSearchResponse)
async def live_search_grounded(
    payload: LiveSearchRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> LiveSearchResponse:
    """Runs real-time Google Search grounded Q&A using the user's X-Gemini-Api-Key header."""
    search_service = request.app.state.search_service
    return await search_service.search(
        query=payload.query,
        language=payload.language,
        api_key=x_gemini_api_key,
    )


@router.post("/briefing", response_model=DailyBriefingResponse)
async def generate_daily_briefing(
    payload: DailyBriefingRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> DailyBriefingResponse:
    """Generates a morning/evening briefing summarizing tasks, unread important
    emails/WhatsApp previews, and missed calls using the user's X-Gemini-Api-Key header.
    """
    store = request.app.state.store
    settings = request.app.state.settings
    pending = await store.list_tasks(include_completed=False)
    urgent_notifs = [n for n in payload.unread_notifications if n.is_urgent]
    assistant_name = (payload.assistant_name or "").strip() or settings.default_assistant_name

    fallback_lines = [
        f"Good {'morning' if payload.mode == 'morning' else 'evening'}! This is {assistant_name}."
    ]
    if pending:
        top_titles = ", ".join(t.title for t in pending[:3])
        fallback_lines.append(f"You have {len(pending)} pending task(s): {top_titles}.")
    else:
        fallback_lines.append("You have no pending tasks right now.")
    if payload.unread_notifications:
        fallback_lines.append(
            f"{len(payload.unread_notifications)} unread message/email alert(s) "
            f"({len(urgent_notifs)} urgent)."
        )
    if payload.missed_calls:
        fallback_lines.append(
            f"{len(payload.missed_calls)} missed call(s): {', '.join(payload.missed_calls[:3])}."
        )
    fallback_text = " ".join(fallback_lines)

    cleaned_key = (x_gemini_api_key or "").strip()
    if not cleaned_key:
        return DailyBriefingResponse(
            mode=payload.mode,
            briefing=fallback_text,
            pending_tasks_count=len(pending),
            urgent_notifications_count=len(urgent_notifs),
            missed_calls_count=len(payload.missed_calls),
            parser_used="heuristic",
            warning="Missing X-Gemini-Api-Key header; used structured fallback briefing.",
        )

    try:
        from google import genai

        client = genai.Client(api_key=cleaned_key)
        tasks_block = "\n".join(
            f"- {t.title} ({t.category}, due {t.due_at.isoformat()}, urgency={t.urgency})"
            for t in pending[:8]
        ) or "None"
        notifs_block = "\n".join(
            f"- [{n.source}] {n.sender}: {n.preview[:120]} (urgent={n.is_urgent})"
            for n in payload.unread_notifications[:8]
        ) or "None"
        calls_block = ", ".join(payload.missed_calls[:5]) or "None"

        prompt = (
            f"You are {assistant_name}. Write a crisp, warm {payload.mode} briefing in {payload.language} "
            "(3-5 short sentences, no markdown bullets).\n"
            f"Pending Tasks:\n{tasks_block}\n\n"
            f"Unread Important Emails/WhatsApp:\n{notifs_block}\n\n"
            f"Missed Calls: {calls_block}"
        )
        response = client.models.generate_content(
            model=settings.gemini_model,
            contents=prompt,
        )
        text = (response.text or "").strip() or fallback_text
        return DailyBriefingResponse(
            mode=payload.mode,
            briefing=text,
            pending_tasks_count=len(pending),
            urgent_notifications_count=len(urgent_notifs),
            missed_calls_count=len(payload.missed_calls),
            parser_used="gemini",
        )
    except Exception as exc:
        return DailyBriefingResponse(
            mode=payload.mode,
            briefing=fallback_text,
            pending_tasks_count=len(pending),
            urgent_notifications_count=len(urgent_notifs),
            missed_calls_count=len(payload.missed_calls),
            parser_used="heuristic",
            warning=f"Gemini briefing failed ({type(exc).__name__}); used structured fallback briefing.",
        )
