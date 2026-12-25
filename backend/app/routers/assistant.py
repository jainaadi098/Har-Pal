from fastapi import APIRouter, Query, Request

from app.models import CallContextResponse, DeviceSettingsSync, LanguageOption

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
