-- supabase/05_delivery_tasks.sql
create table if not exists public.delivery_tasks (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  agent_id uuid references auth.users(id),
  agent_name text,
  agent_phone text,
  status text not null default 'CREATED',
  estimated_delivery timestamptz,
  picked_up_at timestamptz,
  in_transit_at timestamptz,
  out_for_delivery_at timestamptz,
  delivered_at timestamptz,
  delivery_otp text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

drop trigger if exists delivery_tasks_touch on public.delivery_tasks;
create trigger delivery_tasks_touch before update on public.delivery_tasks
  for each row execute function public.touch_updated_at();
