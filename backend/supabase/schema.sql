-- Har Pal — Supabase PostgreSQL Schema
-- Run this script in your Supabase SQL Editor.

create extension if not exists "pgcrypto";

-- 1. Parsed emails log
create table if not exists public.emails (
    id uuid primary key default gen_random_uuid(),
    sender text not null default '',
    subject text not null default '',
    body text not null default '',
    received_at timestamptz not null default now(),
    parsed boolean not null default false,
    created_at timestamptz not null default now()
);

-- 2. Extracted tasks & deadlines
create table if not exists public.tasks (
    id uuid primary key default gen_random_uuid(),
    email_id uuid references public.emails(id) on delete set null,
    title text not null,
    category text not null default 'Personal'
        check (category in ('College', 'Hackathon', 'Course', 'Personal', 'Work')),
    due_at timestamptz not null,
    urgency text not null default 'medium'
        check (urgency in ('low', 'medium', 'high', 'critical')),
    summary text not null default '',
    is_completed boolean not null default false,
    completed_at timestamptz,
    snoozed_until timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index if not exists idx_tasks_due_at on public.tasks (due_at asc);
create index if not exists idx_tasks_completed on public.tasks (is_completed);

-- 3. Per-device / per-user assistant preferences
create table if not exists public.user_settings (
    device_id text primary key,
    assistant_name text not null default 'Har Pal',
    language text not null default 'Hinglish'
        check (language in ('Hinglish', 'Hindi', 'English')),
    call_alerts_enabled boolean not null default true,
    quiet_hours_start text not null default '23:00',
    quiet_hours_end text not null default '07:30',
    updated_at timestamptz not null default now()
);

-- Auto-update updated_at timestamp
create or replace function public.set_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

drop trigger if exists trg_tasks_updated_at on public.tasks;
create trigger trg_tasks_updated_at
before update on public.tasks
for each row execute function public.set_updated_at();

drop trigger if exists trg_user_settings_updated_at on public.user_settings;
create trigger trg_user_settings_updated_at
before update on public.user_settings
for each row execute function public.set_updated_at();

-- Row Level Security (enable and scope policies appropriately for production)
alter table public.emails enable row level security;
alter table public.tasks enable row level security;
alter table public.user_settings enable row level security;

-- Service role bypasses RLS automatically; backend uses SUPABASE_SERVICE_ROLE_KEY.
