from fastapi import APIRouter, Request

router = APIRouter(tags=["health"])


@router.get("/health")
async def health_check(request: Request) -> dict[str, str]:
    store = request.app.state.store
    return {
        "status": "ok",
        "service": "har-pal-backend",
        "storage": store.mode,
    }
