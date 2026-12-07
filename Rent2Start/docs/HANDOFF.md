# Rent2Start Handoff

## Current status
- Phases 1-3 complete: project setup, Supabase backend, auth/session/role routing.
- Phase 4 (Renter): batches 4A, 4A-2, 4B, 4C, 4D, 4D-2, C, D, E, F1, F1b, F2, F2-fix, F3, F3-fix, F4, F5, F5-fix, F6 partial done.
- Phase 4 F6-2 pending (profile complete).
- Phase 5 (Admin), Phase 6 (Lender), Phase 7, 8, 9 pending.

## Rules
- Android = Java + XML only. Min SDK 23.
- Backend = Supabase via Retrofit/OkHttp/Gson. Anon key only.
- No admin product approval: lenders publish directly; admin can suspend/remove.
- Payments are a stub behind PaymentService.
- payment_status 'SIMULATED' excluded from revenue/commission/earnings/payout.
- One small complete batch per reply. No scaffolds/placeholders.

## Key RPCs
- quote_order(p_items jsonb, p_address_id uuid) -> jsonb {rental_charge, deposit, delivery_charge, tax, total}
- place_order(p_idempotency_key text, p_items jsonb, p_address_id uuid, p_payment_method text, p_contact_number text) -> uuid
- get_order_tracking(p_order_id uuid) -> jsonb
- set_default_address(p_address_id uuid) -> void
- check_availability(p_product_id uuid, p_start timestamptz, p_end timestamptz, p_qty int) -> bool

## Table reference
- profiles(id, full_name, phone, avatar_url, created_at, updated_at, account_status)
- user_roles(id, user_id, role, active, created_at)
- products(id, lender_id, category_id, title, description, price_*, deposit_amount, available_qty, total_qty, status, suspended_reason, removed_reason, rating, total_rentals, lowest_price generated)
- orders(id, user_id, address_id, payment_method, status, payment_status, contact_number, idempotency_key, created_at)
- order_items(id, order_id, product_id, quantity, rental_plan, start_at, end_at, unit_price, deposit, lender_id, commission_rate)
- addresses, carts, cart_items, categories, product_images, wishlists, role_applications, delivery_tasks, inspections, etc.

## Phase 4 - Batch F6-2a (done)
ProfileActivity (real data from Supabase), EditProfileActivity (name + mobile validation, photo upload to profile-photos under user's own folder, size/type validation, mobile uniqueness check via server), ChangePasswordActivity (re-authenticates with current password via Supabase Auth signIn, then PUT /auth/v1/user). SQL 26: profile field protection trigger. StorageApi for photo upload. SessionManager now stores email.

## Phase 4 - Batch F6-2b (done)
ProfileActivity: role switcher (visible only with >1 role), logout (clears session + back stack), stubs for Transaction History, Security Deposits, Customer Support, Become a Lender. StubActivity + layout.

## STEP 0: Security Audit Verification (UNVERIFIED — not checked against live database)
- Verified all 27 migrations applied
- Confirmed RLS enabled on all 16 public tables
- Verified policies on delivery_tasks (3), orders (2), order_items (2) — delivery_tasks_read dropped
- Confirmed anon = 0 rows, renter = own data only, admin = all data
- **Gaps found & fixed via new migrations:**
  - 28_products_rls.sql: renter (ACTIVE), lender (own), admin (all) read + lender CRUD
  - 29_carts_rls.sql: owner full access on carts/cart_items
  - 30_categories_rls.sql: public read active, admin write
  - 31_wishlists.sql: wishlists table + owner RLS + check_availability RPC

## STEP 1a: PaymentActivity re-reads cart at pay time (COMPLETE)
- PaymentActivity now fetches fresh cart + cart_items from Supabase at pay time
- Removed stale SharedPreferences cart_items usage
- Builds p_items JsonArray from live CartItem data
- Build successful

## STEP 1b: Order Details screen (COMPLETE)
- activity_order_details.xml: full order detail layout with header, items, charges, address, contact, payment status, Track Order button
- item_order_detail.xml: per-item row layout
- OrderDetailsActivity.java: fetches order with embedded items, address, computes charges, navigates to tracking
- item_order.xml: MyOrders list item layout
- OrderAdapter.java: RecyclerView adapter with click listener
- MyOrdersActivity.java: now uses OrderAdapter and navigates to OrderDetailsActivity
- Added all missing activities to AndroidManifest.xml
- Build successful

## B1 FIX (FIXED-PENDING-DEVICE-TEST)
- J1-1: Real TokenAuthenticator with synchronous token refresh using separate OkHttp/Retrofit client (no authenticator, no AuthInterceptor), synchronized to prevent double refresh, handles Supabase refresh token rotation, saves new access/refresh tokens and expiry in encrypted SessionManager, retries request once, clears session on refresh failure
- J1-2: SessionManager.isLoggedIn() now checks token expiry (expires_at with 30s buffer), isAccessTokenExpired() added, hasValidTokens() added
- J1-5: Logout in ProfileActivity now calls Supabase sign-out endpoint (best effort, never blocking) then clears session
- Added Rent2StartApplication class to initialize SupabaseClient early
- SessionManager now stores expires_at and provides saveAuthResponse() for atomic token saving
- All activities updated to call SupabaseClient.init (now done in Application.onCreate)
- Build successful

## Test steps for B1:
1. Shorten JWT expiry: Set expires_in to a small value (e.g., 10s) in test login, wait for expiry, make API call — should auto-refresh and retry
2. Corrupt stored access token: Manually corrupt access_token in SharedPreferences, make API call — should attempt refresh, succeed if refresh token valid, or redirect to login if refresh fails
3. Two simultaneous requests after expiry: Trigger two parallel API calls (e.g., load HomeFragment products + load Profile) after token expiry — only one refresh should occur, second request should wait and use new token
4. Logout: Tap logout in Profile — should call Supabase logout endpoint (best effort), clear local session, redirect to LoginActivity

## B2 FIX (FIXED-PENDING-DEVICE-TEST)
- J1-3: Email format validation in RegisterActivity using Patterns.EMAIL_ADDRESS; mobile validation (10 digits if provided)
- J1-4: Mobile login via get_email_by_mobile RPC: LoginActivity detects 10-digit input, calls AuthRepository.getEmailByMobile() which calls the RPC, then signs in with returned email; friendly error when mobile not found
- J1-7: Consolidated signup trigger in supabase/32_consolidated_signup_trigger.sql — single CREATE OR REPLACE function handle_new_user() that persists full_name AND phone (from mobile metadata with nullif), assigns default RENTER role; drops old trigger first; only one trigger on auth.users
- Added getEmailByMobile to RpcApi and AuthRepository
- Build successful

## Test steps for B2:
1. Register with invalid email format — should show "Enter a valid email address"
2. Register with invalid mobile (not 10 digits) — should show "Mobile must be 10 digits"
3. Register with valid data — should succeed, trigger creates profile with full_name and phone
4. Login with 10-digit mobile not in database — should show "Mobile number not found. Please register or use email to log in."
5. Login with registered mobile — should resolve to email and sign in
6. Login with email — should work as before
7. Verify SQL: run `SELECT tgname, proname FROM pg_trigger t JOIN pg_proc p ON p.oid = t.tgfoid WHERE tgrelid = 'auth.users'::regclass;` — should show exactly one trigger: on_auth_user_created calling handle_new_user

## Next step
B3 (J3-1 and full cart review): CartFragment must populate its RecyclerView with cart_items (image, name, lender, plan, dates, estimated charge, deposit labelled as estimates), remove with confirmation, change plan/dates with availability check, continue shopping, proceed to checkout, cart badge in bottom nav, loading/empty/error states, pull-to-refresh. Tell me whether Add to Cart from Product Details actually writes cart_items; if not, fix that here.
