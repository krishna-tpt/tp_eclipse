-- =====================================================================
-- OPTIONAL demo / sample data - DEVELOPMENT ONLY. Loaded only with the 'sample' Spring profile:
--     mvn spring-boot:run -Dspring-boot.run.profiles=sample
-- Contains: categories, brands, a 2nd warehouse, suppliers, customers, 9 products, opening stock (with matching
-- stock-ledger entries, so ledger == stock) and one demo user per role.
-- Demo users all have the password  Demo@1234   (never use this profile in production!)
-- GST numbers below are fictitious.
-- =====================================================================
insert into categories (created_at, updated_at, created_by, updated_by, code, name, description, active) values
  (now(), now(), 'migration', 'migration', 'ELEC', 'Electronics', 'Computers and displays', true),
  (now(), now(), 'migration', 'migration', 'ACC',  'Accessories', 'Peripherals and cables', true),
  (now(), now(), 'migration', 'migration', 'STN',  'Stationery',  'Office consumables',    true)
on conflict (code) do nothing;

insert into brands (created_at, updated_at, created_by, updated_by, name, active) values
  (now(), now(), 'migration', 'migration', 'Dell',     true),
  (now(), now(), 'migration', 'migration', 'HP',       true),
  (now(), now(), 'migration', 'migration', 'Logitech', true),
  (now(), now(), 'migration', 'migration', 'Samsung',  true)
on conflict (name) do nothing;

insert into warehouses (created_at, updated_at, created_by, updated_by, code, name, address, active)
values (now(), now(), 'migration', 'migration', 'BLR', 'Bengaluru Warehouse', 'Peenya Industrial Area, Bengaluru', true)
on conflict (code) do nothing;

insert into suppliers (created_at, updated_at, created_by, updated_by, code, name, contact_person, phone, email, gst_number, address, payment_terms_days, opening_balance, active) values
  (now(), now(), 'migration', 'migration', 'DEMO-SUP-001', 'Ingram Micro India',     'Ravi Kumar',  '9840012345', 'sales@ingram.example',   '29AAACI0000A1Z5', 'Bengaluru, Karnataka', 30, 25000, true),
  (now(), now(), 'migration', 'migration', 'DEMO-SUP-002', 'Redington Distributors', 'Meena Iyer',  '9840023456', 'orders@redington.example','33AAACR0000B1Z2', 'Chennai, Tamil Nadu',  45, 0,     true),
  (now(), now(), 'migration', 'migration', 'DEMO-SUP-003', 'Paper & Pens Wholesale', 'Anil Shah',   '9840034567', 'anil@paperpens.example',  '27AAACP0000C1Z8', 'Mumbai, Maharashtra',  15, 0,     true)
on conflict (code) do nothing;

insert into customers (created_at, updated_at, created_by, updated_by, code, name, phone, email, gst_number, billing_address, shipping_address, credit_limit, payment_terms_days, opening_balance, active) values
  (now(), now(), 'migration', 'migration', 'DEMO-CUS-001', 'Zenith Retail Pvt Ltd',  '9900011111', 'accounts@zenith.example', '33AAACZ0000D1Z1', 'T Nagar, Chennai',       'T Nagar, Chennai',       500000, 30, 0, true),
  (now(), now(), 'migration', 'migration', 'DEMO-CUS-002', 'Bright Solutions',       '9900022222', 'buy@bright.example',      '33AAACB0000E1Z7', 'Anna Nagar, Chennai',    'Anna Nagar, Chennai',    100000, 15, 0, true),
  (now(), now(), 'migration', 'migration', 'DEMO-CUS-003', 'Walk-in Customer',       null,         null,                      null,              'Counter sale',           'Counter sale',                0,  0, 0, true)
on conflict (code) do nothing;

-- ---------------------------------------------------------------- products
insert into products (created_at, updated_at, created_by, updated_by, code, name, category_id, brand_id, unit_id, barcode, description,
                      purchase_price, selling_price, tax_percent, min_stock_level, reorder_level, active)
select now(), now(), 'migration', 'migration', v.code, v.name,
       (select id from categories where code = v.cat), (select id from brands where name = v.brand), (select id from units where code = v.unit),
       v.barcode, v.descr, v.buy, v.sell, v.gst, v.minq, v.reorder, true
from (values
  ('DEMO-LAP-001', 'Dell Inspiron 15 Laptop',               'ELEC', 'Dell',     'NOS', '8900000000011', '15.6" i5 16GB 512GB SSD',   55000, 62000, 18,  5,  8),
  ('DEMO-LAP-002', 'HP 14s Laptop',                          'ELEC', 'HP',       'NOS', '8900000000028', '14" i3 8GB 256GB SSD',      42000, 47500, 18,  5,  8),
  ('DEMO-MON-001', 'Samsung 24" Monitor',                    'ELEC', 'Samsung',  'NOS', '8900000000035', 'Full HD IPS',                9500, 11500, 18,  3,  5),
  ('DEMO-MON-002', 'Samsung 27" Curved Monitor',             'ELEC', 'Samsung',  'NOS', '8900000000042', 'Out-of-stock demo item',    18000, 21500, 18,  2,  3),
  ('DEMO-MOU-001', 'Logitech M221 Wireless Mouse',           'ACC',  'Logitech', 'NOS', '8900000000059', 'Silent wireless mouse',        650,   899, 18, 20, 30),
  ('DEMO-KEY-001', 'Logitech K380 Bluetooth Keyboard',       'ACC',  'Logitech', 'NOS', '8900000000066', 'Multi-device keyboard',       1900,  2495, 18, 10, 15),
  ('DEMO-CAB-001', 'HDMI Cable 2m',                          'ACC',  null,       'NOS', '8900000000073', null,                           180,   349, 18, 25, 40),
  ('DEMO-PAP-001', 'A4 Copier Paper (500 sheets)',           'STN',  null,       'BOX', '8900000000080', null,                           280,   340, 12, 20, 30),
  ('DEMO-PEN-001', 'Gel Pen Blue (box of 10)',               'STN',  null,       'BOX', '8900000000097', null,                            60,    95, 12, 30, 50)
) as v(code, name, cat, brand, unit, barcode, descr, buy, sell, gst, minq, reorder)
on conflict (code) do nothing;

-- ---------------------------------------------------------------- opening stock: stock rows AND ledger entries together
create temporary table tmp_opening (product_code varchar(50), warehouse_code varchar(50), qty integer, cost numeric(19,4));
insert into tmp_opening values
  ('DEMO-LAP-001', 'MAIN', 25, 55000), ('DEMO-LAP-001', 'BLR',  6, 55000),
  ('DEMO-LAP-002', 'MAIN',  4, 42000),                                         -- below minimum => low-stock alert
  ('DEMO-MON-001', 'MAIN', 15,  9500), ('DEMO-MON-001', 'BLR',  5,  9500),
  ('DEMO-MOU-001', 'MAIN',120,   650), ('DEMO-MOU-001', 'BLR', 40,   650),
  ('DEMO-KEY-001', 'MAIN',  8,  1900),                                         -- below minimum => low-stock alert
  ('DEMO-CAB-001', 'MAIN',200,   180),
  ('DEMO-PAP-001', 'MAIN', 60,   280),
  ('DEMO-PEN-001', 'MAIN', 25,    60);                                         -- below minimum => low-stock alert
                                                                              -- DEMO-MON-002 has no stock => out-of-stock alert
insert into inventory_stock (created_at, updated_at, created_by, updated_by, product_id, warehouse_id, physical_qty, reserved_qty, damaged_qty, avg_cost, version)
select now(), now(), 'migration', 'migration', p.id, w.id, o.qty, 0, 0, o.cost, 0
from tmp_opening o join products p on p.code = o.product_code join warehouses w on w.code = o.warehouse_code
on conflict (product_id, warehouse_id) do nothing;

insert into stock_movements (created_at, updated_at, created_by, updated_by, product_id, warehouse_id, type, physical_change, reserved_change, damaged_change,
                             physical_after, reserved_after, unit_cost, reference_type, reference_no, remarks)
select now(), now(), 'migration', 'migration', p.id, w.id, 'STOCK_ADJUSTMENT', o.qty, 0, 0, o.qty, 0, o.cost,
       'OPENING_STOCK', 'OPENING-DEMO', 'Opening balance (sample data)'
from tmp_opening o join products p on p.code = o.product_code join warehouses w on w.code = o.warehouse_code
where exists (select 1 from inventory_stock s where s.product_id = p.id and s.warehouse_id = w.id)
  and not exists (select 1 from stock_movements m where m.product_id = p.id and m.warehouse_id = w.id and m.reference_no = 'OPENING-DEMO');

drop table tmp_opening;

-- ---------------------------------------------------------------- demo users: one per role, password Demo@1234
insert into users (created_at, updated_at, created_by, updated_by, username, password, full_name, email, active)
select now(), now(), 'migration', 'migration', u.username, '$2a$10$X9mkKh9DyOcmFZ0zit.XPeD/UQfNd22qI53C8lGCq.CTU48gLr.fq', u.full_name, u.username || '@demo.example', true
from (values
  ('demo_admin',      'Demo Admin'),
  ('purchase_mgr',    'Priya Purchase Manager'),
  ('purchase_staff',  'Pavan Purchase Staff'),
  ('inventory_mgr',   'Ismail Inventory Manager'),
  ('sales_mgr',       'Sandhya Sales Manager'),
  ('sales_staff',     'Suresh Sales Staff'),
  ('accountant',      'Anitha Accountant'),
  ('viewer',          'Vimal Viewer')
) as u(username, full_name)
on conflict (username) do nothing;

insert into user_roles (user_id, role)
select us.id, r.role
from (values
  ('demo_admin', 'ADMIN'), ('purchase_mgr', 'PURCHASE_MANAGER'), ('purchase_staff', 'PURCHASE_STAFF'),
  ('inventory_mgr', 'INVENTORY_MANAGER'), ('sales_mgr', 'SALES_MANAGER'), ('sales_staff', 'SALES_STAFF'),
  ('accountant', 'ACCOUNTANT'), ('viewer', 'VIEWER')
) as r(username, role)
join users us on us.username = r.username
on conflict do nothing;
