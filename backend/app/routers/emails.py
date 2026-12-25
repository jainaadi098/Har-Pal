from typing import Literal, Optional

from fastapi import APIRouter, Header, Query, Request

from app.models import (
    EmailIngestRequest,
    EmailIngestResponse,
    EmailReplyDraftRequest,
    EmailReplyDraftResponse,
    EmailSummarizeRequest,
    EmailSummarizeResponse,
    StoredEmail,
    Task,
)

router = APIRouter(prefix="/api/emails", tags=["emails"])


@router.get("", response_model=list[StoredEmail])
async def list_emails(
    request: Request,
    limit: int = Query(default=50, ge=1, le=200),
) -> list[StoredEmail]:
    """Lists ingested emails stored in Supabase (or in-memory store)."""
    store = request.app.state.store
    rows = await store.list_emails(limit=limit)
    return [StoredEmail.model_validate(row) for row in rows]


@router.post("/ingest", response_model=EmailIngestResponse)
async def ingest_emails(
    payload: EmailIngestRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> EmailIngestResponse:
    """Ingests raw emails, parses deadlines via Gemini using the user's X-Gemini-Api-Key header,
    and falls back safely to heuristic parsing if the header is missing or invalid.
    """
    store = request.app.state.store
    parser = request.app.state.email_parser
    extracted_tasks: list[Task] = []
    used_gemini = False
    used_heuristic = False
    first_warning: Optional[str] = None

    for email in payload.emails:
        saved_email = await store.save_email(
            sender=email.sender,
            subject=email.subject,
            body=email.body,
            received_at=email.received_at,
            parsed=False,
        )
        email_id = str(saved_email["id"])
        result = await parser.parse_email(
            email,
            email_id=email_id,
            api_key=x_gemini_api_key,
        )
        if result.parser_used == "gemini":
            used_gemini = True
        else:
            used_heuristic = True
            if first_warning is None and result.warning:
                first_warning = result.warning

        for task_create in result.tasks:
            created = await store.create_task(task_create)
            extracted_tasks.append(created)

    parser_used: Literal["gemini", "heuristic"] = (
        "gemini" if used_gemini and not used_heuristic else "heuristic"
    )

    return EmailIngestResponse(
        ingested_count=len(payload.emails),
        extracted_tasks=extracted_tasks,
        parser_used=parser_used,
        warning=first_warning,
    )


@router.post("/summarize", response_model=EmailSummarizeResponse)
async def summarize_emails(
    payload: EmailSummarizeRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> EmailSummarizeResponse:
    """Summarizes emails and produces an unread digest using the user's X-Gemini-Api-Key header."""
    parser = request.app.state.email_parser
    return await parser.summarize_emails(
        emails=payload.emails,
        language=payload.language,
        api_key=x_gemini_api_key,
    )


@router.post("/reply-draft", response_model=EmailReplyDraftResponse)
async def draft_email_reply(
    payload: EmailReplyDraftRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> EmailReplyDraftResponse:
    """Drafts a smart reply using the user's X-Gemini-Api-Key header.
    Always flags requires_approval=True so nothing is sent without explicit user confirmation.
    """
    parser = request.app.state.email_parser
    return await parser.draft_reply(
        request=payload,
        api_key=x_gemini_api_key,
    )
