from datetime import datetime
from typing import Literal, Optional
from pydantic import BaseModel, Field, field_validator


TaskCategory = Literal["College", "Hackathon", "Course", "Personal", "Work"]
TaskUrgency = Literal["low", "medium", "high", "critical"]
LanguageOption = Literal["Hinglish", "Hindi", "English"]


class TaskBase(BaseModel):
    title: str = Field(..., min_length=1, max_length=200)
    category: TaskCategory = "Personal"
    due_at: datetime
    urgency: TaskUrgency = "medium"
    summary: str = ""


class TaskCreate(TaskBase):
    email_id: Optional[str] = None


class TaskUpdate(BaseModel):
    title: Optional[str] = Field(default=None, min_length=1, max_length=200)
    category: Optional[TaskCategory] = None
    due_at: Optional[datetime] = None
    urgency: Optional[TaskUrgency] = None
    summary: Optional[str] = None
    is_completed: Optional[bool] = None
    snoozed_until: Optional[datetime] = None


class Task(TaskBase):
    id: str
    email_id: Optional[str] = None
    is_completed: bool = False
    completed_at: Optional[datetime] = None
    snoozed_until: Optional[datetime] = None
    created_at: datetime
    updated_at: datetime


class EmailIngestItem(BaseModel):
    sender: str = ""
    subject: str = ""
    body: str
    received_at: Optional[datetime] = None


class EmailIngestRequest(BaseModel):
    emails: list[EmailIngestItem] = Field(..., min_length=1)


class EmailIngestResponse(BaseModel):
    ingested_count: int
    extracted_tasks: list[Task]
    parser_used: Literal["gemini", "heuristic"] = "heuristic"
    warning: Optional[str] = None


class StoredEmail(BaseModel):
    id: str
    sender: str = ""
    subject: str = ""
    body: str
    received_at: datetime
    parsed: bool = False
    created_at: datetime


class EmailSummarizeRequest(BaseModel):
    emails: list[EmailIngestItem] = Field(..., min_length=1)
    language: LanguageOption = "Hinglish"


class EmailSummaryItem(BaseModel):
    subject: str
    sender: str = ""
    summary: str
    urgency: TaskUrgency = "medium"
    key_points: list[str] = Field(default_factory=list)


class EmailSummarizeResponse(BaseModel):
    summaries: list[EmailSummaryItem]
    digest: str
    parser_used: Literal["gemini", "heuristic"] = "heuristic"
    warning: Optional[str] = None


class EmailReplyDraftRequest(BaseModel):
    sender: str = ""
    subject: str = ""
    body: str
    instructions: str = ""
    language: LanguageOption = "Hinglish"


class EmailReplyDraftResponse(BaseModel):
    subject: str
    body: str
    requires_approval: bool = True
    parser_used: Literal["gemini", "heuristic"] = "heuristic"
    warning: Optional[str] = None


class GroundedSource(BaseModel):
    title: str
    url: str


class LiveSearchRequest(BaseModel):
    query: str = Field(..., min_length=1, max_length=500)
    language: LanguageOption = "Hinglish"


class LiveSearchResponse(BaseModel):
    query: str
    answer: str
    sources: list[GroundedSource] = Field(default_factory=list)
    grounded: bool = False
    warning: Optional[str] = None


class NotificationPreview(BaseModel):
    source: Literal["WhatsApp", "Email"] = "Email"
    sender: str = ""
    preview: str
    is_urgent: bool = False


class DailyBriefingRequest(BaseModel):
    mode: Literal["morning", "evening"] = "morning"
    language: LanguageOption = "Hinglish"
    assistant_name: str = "Har Pal"
    unread_notifications: list[NotificationPreview] = Field(default_factory=list)
    missed_calls: list[str] = Field(default_factory=list)


class DailyBriefingResponse(BaseModel):
    mode: Literal["morning", "evening"]
    briefing: str
    pending_tasks_count: int
    urgent_notifications_count: int
    missed_calls_count: int
    parser_used: Literal["gemini", "heuristic"] = "heuristic"
    warning: Optional[str] = None


class DocumentSummarizeRequest(BaseModel):
    filename: str = "document"
    mime_type: str = "text/plain"
    text_content: str = ""
    base64_data: Optional[str] = None
    language: LanguageOption = "Hinglish"


class DocumentDeadlineItem(BaseModel):
    title: str
    due_hint: str = ""
    category: TaskCategory = "Personal"


class DocumentSummarizeResponse(BaseModel):
    filename: str
    summary: str
    key_points: list[str] = Field(default_factory=list)
    extracted_deadlines: list[DocumentDeadlineItem] = Field(default_factory=list)
    parser_used: Literal["gemini", "heuristic"] = "heuristic"
    warning: Optional[str] = None


class SnoozeRequest(BaseModel):
    minutes: int = Field(default=15, ge=1, le=1440)


class DeviceSettingsSync(BaseModel):
    device_id: str = Field(..., min_length=1, max_length=128)
    assistant_name: str = "Har Pal"
    language: LanguageOption = "Hinglish"
    call_alerts_enabled: bool = True
    quiet_hours_start: str = "23:00"
    quiet_hours_end: str = "07:30"

    @field_validator("assistant_name", mode="before")
    @classmethod
    def default_assistant_name_if_blank(cls, value: Optional[str]) -> str:
        cleaned = (value or "").strip()
        return cleaned if cleaned else "Har Pal"


class CallContextResponse(BaseModel):
    assistant_name: str
    language: LanguageOption
    next_deadline: Optional[Task] = None
    upcoming_tasks: list[Task]
    context_summary: str
