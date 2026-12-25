from datetime import datetime, timedelta, timezone
from typing import Optional

from fastapi import APIRouter, HTTPException, Query, Request, status

from app.models import SnoozeRequest, Task, TaskCreate, TaskUpdate

router = APIRouter(prefix="/api/tasks", tags=["tasks"])


@router.get("", response_model=list[Task])
async def list_tasks(
    request: Request,
    include_completed: bool = Query(default=True),
) -> list[Task]:
    store = request.app.state.store
    return await store.list_tasks(include_completed=include_completed)


@router.get("/next-deadline", response_model=Optional[Task])
async def get_next_deadline(request: Request) -> Optional[Task]:
    store = request.app.state.store
    pending = await store.list_tasks(include_completed=False)
    if not pending:
        return None
    now = datetime.now(timezone.utc)
    future = [t for t in pending if t.due_at >= now]
    return future[0] if future else pending[0]


@router.get("/{task_id}", response_model=Task)
async def get_task(task_id: str, request: Request) -> Task:
    store = request.app.state.store
    task = await store.get_task(task_id)
    if not task:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Task not found")
    return task


@router.post("", response_model=Task, status_code=status.HTTP_201_CREATED)
async def create_task(payload: TaskCreate, request: Request) -> Task:
    store = request.app.state.store
    return await store.create_task(payload)


@router.patch("/{task_id}", response_model=Task)
async def update_task(task_id: str, patch: TaskUpdate, request: Request) -> Task:
    store = request.app.state.store
    updated = await store.update_task(task_id, patch)
    if not updated:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Task not found")
    return updated


@router.post("/{task_id}/complete", response_model=Task)
async def mark_task_done(task_id: str, request: Request) -> Task:
    """Marks a task completed (used by both UI checkboxes and Gemini mark_task_done tool)."""
    store = request.app.state.store
    updated = await store.update_task(task_id, TaskUpdate(is_completed=True))
    if not updated:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Task not found")
    return updated


@router.post("/{task_id}/snooze", response_model=Task)
async def snooze_task_call(task_id: str, body: SnoozeRequest, request: Request) -> Task:
    """Records a snoozed reminder time (paired with Android AlarmManager reschedule)."""
    store = request.app.state.store
    snoozed_until = datetime.now(timezone.utc) + timedelta(minutes=body.minutes)
    updated = await store.update_task(task_id, TaskUpdate(snoozed_until=snoozed_until))
    if not updated:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Task not found")
    return updated


@router.delete("/{task_id}", status_code=status.HTTP_204_NO_CONTENT)
async def delete_task(task_id: str, request: Request) -> None:
    store = request.app.state.store
    deleted = await store.delete_task(task_id)
    if not deleted:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Task not found")
