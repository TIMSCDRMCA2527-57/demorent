-- supabase/49_assign_lender_role.sql
-- Run this in Supabase SQL Editor to assign LENDER role to a user
-- Replace 'USER_UUID_HERE' with the actual user UUID from auth.users

-- Option 1: Assign to a specific user (replace USER_UUID_HERE)
INSERT INTO public.user_roles (user_id, role, active)
VALUES ('uid_here', 'LENDER', true)
ON CONFLICT (user_id, role) DO UPDATE SET active = true, updated_at = now();

-- Option 2: Assign to the currently logged-in user (run as the user themselves)
-- INSERT INTO public.user_roles (user_id, role, active)
-- VALUES (auth.uid(), 'LENDER', true)
-- ON CONFLICT (user_id, role) DO UPDATE SET active = true, updated_at = now();

-- Verify the assignment
SELECT ur.user_id, ur.role, ur.active, ur.created_at, ur.updated_at, u.email
FROM public.user_roles ur
JOIN auth.users u ON u.id = ur.user_id
WHERE ur.role = 'LENDER' AND ur.active = true;