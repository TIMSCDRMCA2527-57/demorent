-- supabase/24_order_tracking_rpc.sql
create or replace function public.get_order_tracking(p_order_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_order record;
  v_task record;
begin
  select * into v_order from public.orders where id = p_order_id and user_id = auth.uid();
  if not found then raise exception 'not allowed'; end if;
  select * into v_task from public.delivery_tasks where order_id = p_order_id limit 1;
  return jsonb_build_object(
    'order_status', v_order.status,
    'created_at', v_order.created_at,
    'task_status', v_task.status,
    'agent_name', v_task.agent_name,
    'agent_phone', v_task.agent_phone,
    'delivery_address', v_order.address_id,
    'estimated_delivery', v_task.estimated_delivery,
    'otp', v_task.delivery_otp
  );
end;
$$;
grant execute on function public.get_order_tracking(uuid) to authenticated;
