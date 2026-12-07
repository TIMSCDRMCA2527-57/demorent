-- ============================================================================
-- CONSOLIDATED MIGRATION 03: TABLE GRANTS
-- Run AFTER 02_rpc_functions.sql - All table-level GRANTs for authenticated role
-- PostgREST checks table GRANTs before RLS policies
-- ============================================================================

-- Core tables
grant select on public.profiles to authenticated;
grant select on public.categories to authenticated;
grant select on public.products to authenticated;
grant select on public.user_roles to authenticated;

-- Lender tables (INSERT/UPDATE/DELETE handled by RLS policies)
grant insert, update, delete on public.products to authenticated;
grant insert, update, delete on public.product_images to authenticated;

-- Role applications
grant select, insert on public.role_applications to authenticated;

-- User roles (admin operations via RPC, but grant for completeness)
grant select, insert, update, delete on public.user_roles to authenticated;

-- Wishlists
grant select, insert, delete on public.wishlists to authenticated;

-- Banners (admin writes)
grant insert, update, delete on public.banners to authenticated;

-- Notifications
grant select, update on public.notifications to authenticated;

-- Orders (RLS handles access)
grant select on public.orders to authenticated;
grant select on public.order_items to authenticated;

-- Addresses, carts, cart_items
grant select, insert, update, delete on public.addresses to authenticated;
grant select, insert, update, delete on public.carts to authenticated;
grant select, insert, update, delete on public.cart_items to authenticated;

-- Delivery tasks
grant select on public.delivery_tasks to authenticated;

-- Payments, transactions, platform_settings
grant select on public.payments to authenticated;
grant select on public.transactions to authenticated;
grant select on public.platform_settings to authenticated;

-- RPC function grants (already granted in 02_rpc_functions.sql, but listing for completeness)
-- All RPCs use: grant execute on function public.<function_name>(...) to authenticated;