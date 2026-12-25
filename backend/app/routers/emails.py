from typing import Literal, Optional

from fastapi import APIRouter, Header, Request

from app.models import EmailIngestRequest, EmailIngestResponse, Task

router = APIRouter(prefix="/api/emails", tags=["emails"])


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
