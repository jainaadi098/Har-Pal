import base64
import json
import re
from typing import Any, Optional

from fastapi import APIRouter, Header, Request

from app.models import (
    DocumentDeadlineItem,
    DocumentSummarizeRequest,
    DocumentSummarizeResponse,
    TaskCategory,
)

router = APIRouter(prefix="/api/documents", tags=["documents"])

VALID_CATEGORIES: set[str] = {"College", "Hackathon", "Course", "Personal", "Work"}


@router.post("/summarize", response_model=DocumentSummarizeResponse)
async def summarize_document(
    payload: DocumentSummarizeRequest,
    request: Request,
    x_gemini_api_key: Optional[str] = Header(default=None, alias="X-Gemini-Api-Key"),
) -> DocumentSummarizeResponse:
    """Summarizes text, PDF, or image documents (with OCR/deadline extraction)
    strictly using the user's X-Gemini-Api-Key header.
    """
    settings = request.app.state.settings
    cleaned_key = (x_gemini_api_key or "").strip()

    if not cleaned_key:
        return _heuristic_summary(
            payload,
            warning="Missing X-Gemini-Api-Key header; used fallback text summary.",
        )

    try:
        from google import genai
        from google.genai import types

        client = genai.Client(api_key=cleaned_key)
        instruction = (
            f"You are Har Pal's document analyst. Read this document ({payload.filename}) "
            f"and respond in {payload.language}. Return ONLY valid JSON (no markdown fences):\n"
            '{"summary": "concise 2-4 sentence summary", "key_points": ["..."], '
            '"extracted_deadlines": [{"title": "...", "due_hint": "...", '
            '"category": "College|Hackathon|Course|Personal|Work"}]}'
        )
        contents: list[Any] = [instruction]

        if payload.text_content.strip():
            contents.append(payload.text_content[:12000])

        if payload.base64_data and payload.base64_data.strip():
            raw_bytes = base64.b64decode(payload.base64_data)
            contents.append(types.Part.from_bytes(data=raw_bytes, mime_type=payload.mime_type))

        response = client.models.generate_content(
            model=settings.gemini_model,
            contents=contents,
        )
        raw_text = re.sub(r"^```(?:json)?\s*", "", (response.text or "").strip())
        raw_text = re.sub(r"\s*```$", "", raw_text)
        data = json.loads(raw_text)

        deadlines: list[DocumentDeadlineItem] = []
        for item in data.get("extracted_deadlines", [])[:8]:
            if not isinstance(item, dict) or not item.get("title"):
                continue
            cat = str(item.get("category", "Personal"))
            if cat not in VALID_CATEGORIES:
                cat = "Personal"
            deadlines.append(
                DocumentDeadlineItem(
                    title=str(item["title"])[:120],
                    due_hint=str(item.get("due_hint", ""))[:80],
                    category=cat,  # type: ignore[arg-type]
                )
            )

        key_points = [str(p)[:180] for p in data.get("key_points", [])][:6]
        summary = str(data.get("summary", "")).strip() or f"Analyzed {payload.filename}."

        return DocumentSummarizeResponse(
            filename=payload.filename,
            summary=summary,
            key_points=key_points,
            extracted_deadlines=deadlines,
            parser_used="gemini",
        )
    except Exception as exc:
        err_lower = str(exc).lower()
        warning = (
            "Invalid X-Gemini-Api-Key header; used fallback text summary."
            if any(k in err_lower for k in ("api key", "api_key", "unauthorized", "permission", "401", "403", "invalid"))
            else f"Document summarization failed ({type(exc).__name__}); used fallback text summary."
        )
        return _heuristic_summary(payload, warning=warning)


def _heuristic_summary(payload: DocumentSummarizeRequest, warning: str) -> DocumentSummarizeResponse:
    text = " ".join(payload.text_content.strip().split())
    if text:
        summary = text[:320] + ("…" if len(text) > 320 else "")
        deadlines: list[DocumentDeadlineItem] = []
        for kw in ("deadline", "due", "submit", "exam", "viva"):
            if kw in text.lower():
                deadlines.append(
                    DocumentDeadlineItem(
                        title=f"Review {payload.filename}",
                        due_hint="Mentioned in document",
                        category="College" if kw in ("exam", "viva") else "Personal",
                    )
                )
                break
        return DocumentSummarizeResponse(
            filename=payload.filename,
            summary=summary,
            key_points=[f"Source: {payload.filename}"],
            extracted_deadlines=deadlines,
            parser_used="heuristic",
            warning=warning,
        )

    return DocumentSummarizeResponse(
        filename=payload.filename,
        summary=f"Received {payload.filename} ({payload.mime_type}). Add a valid Gemini API key in Settings for OCR and full summarization.",
        key_points=[],
        extracted_deadlines=[],
        parser_used="heuristic",
        warning=warning,
    )
