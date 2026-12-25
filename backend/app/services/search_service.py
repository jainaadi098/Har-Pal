import json
import re
from typing import Optional

from app.config import Settings
from app.models import (
    GroundedSource,
    LanguageOption,
    LiveSearchResponse,
)


class GroundedSearchService:
    """Performs live web-grounded answers using Gemini Google Search grounding
    strictly with the caller's X-Gemini-Api-Key header.
    """

    def __init__(self, settings: Settings) -> None:
        self._settings = settings

    async def search(
        self,
        query: str,
        language: LanguageOption = "Hinglish",
        api_key: Optional[str] = None,
    ) -> LiveSearchResponse:
        cleaned_key = (api_key or "").strip()
        if not cleaned_key:
            return LiveSearchResponse(
                query=query,
                answer="Live search needs your Gemini API key saved in Settings (sent via X-Gemini-Api-Key).",
                sources=[],
                grounded=False,
                warning="Missing X-Gemini-Api-Key header; cannot run Google Search grounding.",
            )

        try:
            from google import genai
            from google.genai import types

            client = genai.Client(api_key=cleaned_key)
            prompt = (
                f"Answer concisely in {language}. Use live search for up-to-date facts "
                f"(weather, news, sports scores, current info).\nQuery: {query}"
            )
            config = types.GenerateContentConfig(
                tools=[types.Tool(google_search=types.GoogleSearch())],
            )
            response = client.models.generate_content(
                model=self._settings.gemini_model,
                contents=prompt,
                config=config,
            )
            answer_text = (response.text or "").strip()
            sources = self._extract_sources(response)
            if not answer_text:
                answer_text = "I could not find a clear answer right now."
            return LiveSearchResponse(
                query=query,
                answer=answer_text,
                sources=sources,
                grounded=bool(sources) or True,
            )
        except Exception as exc:
            err_text = str(exc)
            if any(
                token in err_text.lower()
                for token in ("api key", "api_key", "unauthorized", "permission", "401", "403", "invalid")
            ):
                warning = "Invalid X-Gemini-Api-Key header; Google Search grounding failed."
            else:
                warning = f"Google Search grounding failed ({type(exc).__name__})."
            return LiveSearchResponse(
                query=query,
                answer="Unable to fetch live grounded results right now.",
                sources=[],
                grounded=False,
                warning=warning,
            )

    def _extract_sources(self, response: object) -> list[GroundedSource]:
        sources: list[GroundedSource] = []
        seen_urls: set[str] = set()
        candidates = getattr(response, "candidates", None) or []
        for cand in candidates:
            metadata = getattr(cand, "grounding_metadata", None)
            chunks = getattr(metadata, "grounding_chunks", None) or []
            for chunk in chunks:
                web = getattr(chunk, "web", None)
                if web is None:
                    continue
                url = str(getattr(web, "uri", "") or "").strip()
                title = str(getattr(web, "title", "") or url).strip()
                if url and url not in seen_urls and re.match(r"^https?://", url):
                    seen_urls.add(url)
                    sources.append(GroundedSource(title=title[:120], url=url))
        return sources[:6]
