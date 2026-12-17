-- =====================================================================
-- V2: reference data every installation needs (units, GST slabs, default category,
--     main warehouse, company settings).
-- Idempotent on purpose: databases adopted from an older build (baseline) may already contain these rows.
-- The admin USER is NOT created here - it is created at startup by DataSeeder from
-- app.seed.admin-username / app.seed.admin-password (env-overridable), so no password hash lives in git.
-- User roles are an enum stored in user_roles; there is no roles table to fill.
-- =====================================================================
insert into units (created_at, updated_at, created_by, updated_by, code, name, active) values
  (now(), now(), 'migration', 'migration', 'NOS', 'Numbers',  true),
  (now(), now(), 'migration', 'migration', 'KG',  'Kilogram', true),
  (now(), now(), 'migration', 'migration', 'BOX', 'Box',      true),
  (now(), now(), 'migration', 'migration', 'LTR', 'Litre',    true),
  (now(), now(), 'migration', 'migration', 'MTR', 'Metre',    true)
on conflict (code) do nothing;

insert into tax_rates (created_at, updated_at, created_by, updated_by, name, percentage, active) values
  (now(), now(), 'migration', 'migration', 'GST 0%',   0, true),
  (now(), now(), 'migration', 'migration', 'GST 5%',   5, true),
  (now(), now(), 'migration', 'migration', 'GST 12%', 12, true),
  (now(), now(), 'migration', 'migration', 'GST 18%', 18, true),
  (now(), now(), 'migration', 'migration', 'GST 28%', 28, true)
on conflict (name) do nothing;

insert into categories (created_at, updated_at, created_by, updated_by, code, name, active)
values (now(), now(), 'migration', 'migration', 'GEN', 'General', true)
on conflict (code) do nothing;

insert into warehouses (created_at, updated_at, created_by, updated_by, code, name, active)
values (now(), now(), 'migration', 'migration', 'MAIN', 'Main Warehouse', true)
on conflict (code) do nothing;

insert into company_settings (created_at, updated_at, created_by, updated_by, company_name, currency)
select now(), now(), 'migration', 'migration', 'My Company Pvt Ltd', 'INR'
where not exists (select 1 from company_settings);
