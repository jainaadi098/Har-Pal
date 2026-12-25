from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.config import Settings, get_settings
from app.db.supabase_client import SupabaseStore
from app.routers import assistant, documents, emails, health, tasks
from app.services.email_parser import EmailParserService
from app.services.search_service import GroundedSearchService


def create_app(settings_override: Settings | None = None) -> FastAPI:
    settings = settings_override or get_settings()

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        app.state.settings = settings
        app.state.store = SupabaseStore(settings)
        app.state.email_parser = EmailParserService(settings)
        app.state.search_service = GroundedSearchService(settings)
        yield

    app = FastAPI(
        title="Har Pal API",
        description="Backend for Har Pal Android app — email deadline parsing, Supabase storage, and Gemini Live context.",
        version="1.0.0",
        lifespan=lifespan,
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origin_list,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    app.include_router(health.router)
    app.include_router(tasks.router)
    app.include_router(emails.router)
    app.include_router(assistant.router)
    app.include_router(documents.router)
    return app


app = create_app()
