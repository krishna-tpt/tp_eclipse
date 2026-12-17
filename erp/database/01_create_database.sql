-- =====================================================================
-- ONLY THIS IS REQUIRED. Run once as the PostgreSQL superuser (postgres).
-- All tables, indexes and constraints are created automatically by the
-- application on first start (Hibernate ddl-auto=update).
--
--   psql -U postgres -f database/01_create_database.sql
-- =====================================================================
CREATE DATABASE erpdb WITH ENCODING 'UTF8';

-- Optional: a dedicated application user instead of 'postgres'
-- (then set DB_USERNAME / DB_PASSWORD environment variables)
-- CREATE USER erp_user WITH PASSWORD 'change_me';
-- GRANT ALL PRIVILEGES ON DATABASE erpdb TO erp_user;
-- \c erpdb
-- GRANT ALL ON SCHEMA public TO erp_user;
