'use strict';
/* =====================================================================
   Nimbus ERP - pages, router, shell, login
   ===================================================================== */
const PAGES = {};
const NAV = [
  { group: 'Overview', items: [{ id: 'dashboard', label: 'Dashboard', icon: 'grid' }] },
  { group: 'Master data', items: [
    { id: 'products', label: 'Products', icon: 'box' }, { id: 'categories', label: 'Categories', icon: 'layers' },
    { id: 'brands', label: 'Brands', icon: 'tag' }, { id: 'units', label: 'Units', icon: 'sliders' },
    { id: 'taxes', label: 'Tax rates', icon: 'percent' }, { id: 'suppliers', label: 'Suppliers', icon: 'truck' },
    { id: 'customers', label: 'Customers', icon: 'users' }, { id: 'warehouses', label: 'Warehouses', icon: 'warehouse' },
    { id: 'company', label: 'Company settings', icon: 'sliders' }] },
  { group: 'Purchase', items: [
    { id: 'requisitions', label: 'Requisitions', icon: 'clipboard' }, { id: 'rfqs', label: 'RFQ & quotes', icon: 'file' },
    { id: 'purchase-orders', label: 'Purchase orders', icon: 'cart' }, { id: 'grns', label: 'Goods receipts', icon: 'inbox' },
    { id: 'purchase-invoices', label: 'Purchase invoices', icon: 'file' }, { id: 'purchase-returns', label: 'Purchase returns', icon: 'repeat' }] },
  { group: 'Inventory', items: [
    { id: 'stock', label: 'Stock', icon: 'box' }, { id: 'ledger', label: 'Stock ledger', icon: 'book' },
    { id: 'adjustments', label: 'Adjustments', icon: 'edit' }, { id: 'transfers', label: 'Transfers', icon: 'repeat' },
    { id: 'alerts', label: 'Stock alerts', icon: 'alert' }, { id: 'batches', label: 'Batches & expiry', icon: 'layers' },
    { id: 'valuation', label: 'Valuation', icon: 'dollar' }] },
  { group: 'Sales', items: [
    { id: 'sales-quotations', label: 'Quotations', icon: 'file' }, { id: 'sales-orders', label: 'Sales orders', icon: 'cart' },
    { id: 'deliveries', label: 'Deliveries', icon: 'truck' }, { id: 'sales-invoices', label: 'Sales invoices', icon: 'file' },
    { id: 'sales-returns', label: 'Sales returns', icon: 'repeat' }] },
  { group: 'Payments', items: [
    { id: 'supplier-payments', label: 'Supplier payments', icon: 'card' }, { id: 'customer-payments', label: 'Collections', icon: 'dollar' },
    { id: 'outstanding', label: 'Outstanding', icon: 'activity' }] },
  { group: 'Reports', items: [
    { id: 'r-purchases', label: 'Purchase report', icon: 'bars' }, { id: 'r-sales', label: 'Sales report', icon: 'bars' },
    { id: 'r-stock', label: 'Stock report', icon: 'bars' }, { id: 'r-warehouses', label: 'Warehouse report', icon: 'bars' },
    { id: 'r-suppliers', label: 'Supplier report', icon: 'bars' }, { id: 'r-customers', label: 'Customer report', icon: 'bars' },
    { id: 'r-outstanding', label: 'Outstanding report', icon: 'bars' }, { id: 'r-gst', label: 'GST report', icon: 'percent' },
    { id: 'r-profit', label: 'Profit report', icon: 'up' }] },
  { group: 'Administration', roles: 'admin', items: [
    { id: 'users', label: 'Users & roles', icon: 'shield' }, { id: 'audit', label: 'Audit log', icon: 'list' }] },
];
const TITLES = {};
NAV.forEach(g => g.items.forEach(i => { TITLES[i.id] = { label: i.label, group: g.group }; }));

/* ---------------------------------------------------------------- generic building blocks */
function pageHead(title, sub, actions) {
  return h('div', { class: 'page-head' }, h('div', null, h('h1', null, title), sub ? h('p', null, sub) : null),
    actions && actions.length ? h('div', { class: 'actions' }, actions) : null);
}
const act = (label, url, o = {}) => ({ label, url, ...o });

async function runAction(a, row, reload) {
  const exec = async vals => {
    const url = a.url(row, vals);
    const body = a.body ? a.body(row, vals) : (a.fields ? vals : undefined);
    await api(url, { method: a.method || 'POST', body });
    clearLookups(); toast(a.done || `${a.label} — done`); if (reload) reload();
  };
  if (a.form) { a.form(row, reload); return; }
  if (a.fields) {
    openForm({ title: a.label, subtitle: a.subtitle ? a.subtitle(row) : undefined, fields: typeof a.fields === 'function' ? a.fields(row) : a.fields,
      values: a.values ? a.values(row) : {}, submit: a.label, onSubmit: exec });
    return;
  }
  if (a.confirm) {
    const ok = await confirmDialog(typeof a.confirm === 'function' ? a.confirm(row) : a.confirm, { danger: a.cls === 'bad', okLabel: a.label });
    if (!ok) return;
  }
  try { await exec(); } catch (e) { toast(e.message, 'err'); }
}

function resourcePage(cfg) {
  return {
    title: cfg.title, subtitle: cfg.subtitle,
    async render(root) {
      let page = 0, q = '';
      const filterVals = {};
      const size = cfg.size || 12;
      const holder = h('div'), pager = h('div', { class: 'pager' });
      const card = h('div', { class: 'card' });
      const toolbar = h('div', { class: 'toolbar' });
      const reload = () => load();

      if (cfg.search) {
        const inp = h('input', { class: 'input', placeholder: cfg.search === true ? 'Search…' : cfg.search });
        let t; inp.addEventListener('input', () => { clearTimeout(t); t = setTimeout(() => { q = inp.value.trim(); page = 0; load(); }, 300); });
        toolbar.append(h('div', { class: 'search' }, icon('search', 16), inp));
      }
      if (cfg.filters) {
        const fl = h('div', { class: 'filters' });
        cfg.filters.forEach(f => {
          const c = makeControl({ ...f, placeholder: f.label }, null, null);
          c.on(v => { filterVals[f.name] = v; page = 0; load(); });
          fl.append(c.el);
        });
        toolbar.append(fl);
      }
      if (toolbar.children.length) card.append(toolbar);
      card.append(holder, pager);

      const heads = (cfg.creates || []).filter(c => can(c.roles)).map((c, i) =>
        h('button', { class: 'btn' + (i === 0 ? ' primary' : ''), onclick: () => c.run(reload) }, icon(c.icon || 'plus', 16), c.label));
      root.append(pageHead(cfg.title, cfg.subtitle, heads), card);

      async function openDetail(row) {
        try {
          const data = cfg.detailUrl ? await api(cfg.detailUrl(row)) : row;
          showDetail(cfg.itemTitle ? cfg.itemTitle(row) : (row.docNo || row.name || row.username || 'Details'), data);
        } catch (e) { toast(e.message, 'err'); }
      }
      async function load() {
        holder.replaceChildren(skeleton());
        try {
          const qs = new URLSearchParams();
          qs.set('page', page); qs.set('size', size);
          if (cfg.sort) qs.set('sort', cfg.sort);
          if (q) qs.set('q', q);
          Object.entries(filterVals).forEach(([k, v]) => { if (v != null && v !== '') qs.set(k, v); });
          const data = await api(cfg.url + (cfg.url.includes('?') ? '&' : '?') + qs);
          const rows = asList(data);
          const pages = (data && data.totalPages) || 1;
          const actions = cfg.actions ? row => cfg.actions(row).filter(a => can(a.roles) && (!a.show || a.show(row)))
            .map(a => h('button', { class: 'btn sm ' + (a.cls || 'ok'), onclick: () => runAction(a, row, reload) }, a.label)) : null;
          holder.replaceChildren(rows.length ? table(cfg.columns, rows, { onRow: cfg.noDetail ? null : openDetail, actions }) : emptyState(cfg.empty || 'No records found'));
          const total = data && data.totalElements != null ? data.totalElements : rows.length;
          pager.replaceChildren(
            h('span', null, `${num(total)} record${total === 1 ? '' : 's'}`), h('span', { class: 'spacer' }),
            h('button', { class: 'btn sm', disabled: page <= 0, onclick: () => { page--; load(); } }, '← Prev'),
            h('span', null, `Page ${page + 1} of ${pages}`),
            h('button', { class: 'btn sm', disabled: page + 1 >= pages, onclick: () => { page++; load(); } }, 'Next →'));
          if (pages <= 1 && total <= size) pager.replaceChildren(h('span', null, `${num(total)} record${total === 1 ? '' : 's'}`));
        } catch (e) { holder.replaceChildren(h('div', { class: 'empty' }, h('b', null, 'Could not load data'), h('p', null, e.message))); }
      }
      load();
    },
  };
}

/* ---------------------------------------------------------------- shared form pieces */
const T = (name, label, o = {}) => ({ name, label, type: 'text', ...o });
const N = (name, label, o = {}) => ({ name, label, type: 'number', ...o });
const D = (name, label, o = {}) => ({ name, label, type: 'date', ...o });
const SEL = (name, label, from, o = {}) => ({ name, label, type: 'select', optionsFrom: from, ...o });
const productCol = { name: 'productId', label: 'Product', type: 'select', optionsFrom: 'products', required: true, w: '2.4fr' };
const qtyCol = { name: 'quantity', label: 'Qty', type: 'number', required: true, w: '80px', min: 1, step: 1 };
const pricedLines = from => ({
  name: 'items', label: 'Items', type: 'lines', required: true, totals: true, defaults: { quantity: 1 },
  cols: [productCol, qtyCol, { name: 'unitPrice', label: 'Unit price', type: 'number', autoFrom: from, w: '120px' },
    { name: 'discountPercent', label: 'Disc %', type: 'number', w: '80px' },
    { name: 'taxPercent', label: 'Tax %', type: 'number', autoFrom: 'taxPercent', w: '80px' }],
});
const returnLines = from => ({
  name: 'items', label: 'Returned items', type: 'lines', required: true, defaults: { quantity: 1 },
  cols: [productCol, qtyCol, { name: 'unitPrice', label: 'Unit price', type: 'number', autoFrom: from, w: '120px' },
    { name: 'taxPercent', label: 'Tax %', type: 'number', autoFrom: 'taxPercent', w: '80px' }],
});
const STATUS = a => a.map(s => ({ v: s, l: s.replace(/_/g, ' ') }));
const submitTo = (url, msg, reload, extra) => async v => {
  await api(url, { method: 'POST', body: extra ? extra(v) : v });
  clearLookups(); toast(msg); if (reload) reload();
};
const REASON = [{ name: 'reason', label: 'Reason', type: 'textarea', required: true }];
const rejectAction = (label, urlFn, roles, show) => act(label, urlFn, { cls: 'bad', roles, show, fields: REASON });

/* ---------------------------------------------------------------- MASTER DATA */
function masterPage({ title, subtitle, singular, url, columns, fields, toForm, search, noActive }) {
  const editFields = noActive ? fields : [...fields, { name: 'active', label: 'Active', type: 'checkbox', default: true }];
  return resourcePage({
    title, subtitle, url, sort: 'id,desc', search, columns,
    creates: [{ label: 'New ' + singular, roles: 'admin', run: reload => openForm({ title: 'New ' + singular, fields, values: {}, submit: 'Create', onSubmit: submitTo(url, singular + ' created', reload) }) }],
    actions: () => [
      { label: 'Edit', roles: 'admin', form: (row, reload) => openForm({ title: 'Edit ' + singular, fields: editFields, values: toForm ? toForm(row) : row, submit: 'Save changes',
        onSubmit: async v => { await api(`${url}/${row.id}`, { method: 'PUT', body: v }); clearLookups(); toast('Saved'); reload(); } }) },
      { label: 'Deactivate', cls: 'bad', roles: 'admin', show: r => r.active, confirm: r => `Deactivate "${r.name || r.code}"? Existing documents are kept.`, url: r => `${url}/${r.id}`, method: 'DELETE', done: 'Deactivated' },
    ],
  });
}
const activeCol = { l: 'Status', k: 'active', fmt: r => badge(r.active ? 'Active' : 'Inactive') };
PAGES.products = masterPage({
  title: 'Products', subtitle: 'Items you buy, stock and sell', singular: 'product', url: '/api/master/products', search: 'Search name, code or barcode…', noActive: true,
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, { l: 'Category', k: 'category.name' }, { l: 'Unit', k: 'unit.code' },
    { l: 'Purchase', k: 'purchasePrice', t: 'money' }, { l: 'Selling', k: 'sellingPrice', t: 'money' }, { l: 'GST', k: 'taxPercent', t: 'pct' }, { l: 'Min stock', k: 'minStockLevel', t: 'num' }, activeCol],
  toForm: r => ({ ...r, categoryId: r.category && r.category.id, brandId: r.brand && r.brand.id, unitId: r.unit && r.unit.id }),
  fields: [T('code', 'Product code / SKU', { required: true }), T('name', 'Product name', { required: true }),
    SEL('categoryId', 'Category', 'categories'), SEL('brandId', 'Brand', 'brands'), SEL('unitId', 'Unit', 'units'), T('barcode', 'Barcode'),
    N('purchasePrice', 'Purchase price (₹)'), N('sellingPrice', 'Selling price (₹)'), N('taxPercent', 'GST %', { hint: 'e.g. 18' }),
    N('minStockLevel', 'Minimum stock', { step: 1 }), N('reorderLevel', 'Reorder level', { step: 1 }), { name: 'description', label: 'Description', type: 'textarea' }],
});
PAGES.categories = masterPage({ title: 'Categories', singular: 'category', url: '/api/master/categories',
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, { l: 'Description', k: 'description' }, activeCol],
  fields: [T('code', 'Code', { required: true }), T('name', 'Name', { required: true }), { name: 'description', label: 'Description', type: 'textarea' }] });
PAGES.brands = masterPage({ title: 'Brands', singular: 'brand', url: '/api/master/brands',
  columns: [{ l: 'Name', k: 'name', t: 'strong' }, activeCol], fields: [T('name', 'Brand name', { required: true })] });
PAGES.units = masterPage({ title: 'Units of measure', singular: 'unit', url: '/api/master/units',
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, activeCol], fields: [T('code', 'Code', { required: true }), T('name', 'Name', { required: true })] });
PAGES.taxes = masterPage({ title: 'Tax rates', subtitle: 'GST slabs used on documents', singular: 'tax rate', url: '/api/master/taxes',
  columns: [{ l: 'Name', k: 'name', t: 'strong' }, { l: 'Rate', k: 'percentage', t: 'pct' }, activeCol],
  fields: [T('name', 'Name', { required: true }), N('percentage', 'Percentage', { required: true })] });
PAGES.warehouses = masterPage({ title: 'Warehouses', singular: 'warehouse', url: '/api/master/warehouses',
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, { l: 'Address', k: 'address' }, activeCol],
  fields: [T('code', 'Code', { required: true }), T('name', 'Name', { required: true }), T('address', 'Address', { full: true })] });
PAGES.suppliers = masterPage({ title: 'Suppliers', subtitle: 'Vendors you purchase from', singular: 'supplier', url: '/api/master/suppliers',
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, { l: 'Contact', k: 'contactPerson' }, { l: 'Phone', k: 'phone' }, { l: 'GST no.', k: 'gstNumber' },
    { l: 'Terms (days)', k: 'paymentTermsDays', t: 'num' }, { l: 'Opening bal.', k: 'openingBalance', t: 'money' }, activeCol],
  fields: [T('code', 'Supplier code', { required: true }), T('name', 'Supplier name', { required: true }), T('contactPerson', 'Contact person'), T('phone', 'Phone'),
    { name: 'email', label: 'Email', type: 'email' }, T('gstNumber', 'GST number'), N('paymentTermsDays', 'Payment terms (days)', { step: 1 }),
    N('openingBalance', 'Opening balance (₹)', { hint: 'Amount you already owe this supplier' }), { name: 'address', label: 'Address', type: 'textarea' }] });
PAGES.customers = masterPage({ title: 'Customers', subtitle: 'People and companies you sell to', singular: 'customer', url: '/api/master/customers',
  columns: [{ l: 'Code', k: 'code', t: 'strong' }, { l: 'Name', k: 'name' }, { l: 'Phone', k: 'phone' }, { l: 'GST no.', k: 'gstNumber' },
    { l: 'Credit limit', k: 'creditLimit', t: 'money' }, { l: 'Terms (days)', k: 'paymentTermsDays', t: 'num' }, { l: 'Opening bal.', k: 'openingBalance', t: 'money' }, activeCol],
  fields: [T('code', 'Customer code', { required: true }), T('name', 'Customer name', { required: true }), T('phone', 'Phone'), { name: 'email', label: 'Email', type: 'email' },
    T('gstNumber', 'GST number'), N('creditLimit', 'Credit limit (₹)', { hint: '0 = no limit' }), N('paymentTermsDays', 'Payment terms (days)', { step: 1 }),
    N('openingBalance', 'Opening balance (₹)'), { name: 'billingAddress', label: 'Billing address', type: 'textarea' }, { name: 'shippingAddress', label: 'Shipping address', type: 'textarea' }] });

PAGES.company = {
  title: 'Company settings', subtitle: 'Shown on receipts and invoices',
  async render(root) {
    const s = await api('/api/master/company-settings');
    const form = buildForm([T('companyName', 'Company name', { required: true }), T('gstNumber', 'GST number'), T('phone', 'Phone'), { name: 'email', label: 'Email', type: 'email' },
      T('currency', 'Currency'), { name: 'address', label: 'Address', type: 'textarea' }, { name: 'invoiceTerms', label: 'Invoice terms & conditions', type: 'textarea' }], s);
    const btn = h('button', { class: 'btn primary', onclick: async () => {
      const p = form.validate(); if (p) { toast(p, 'err'); return; }
      try { await api('/api/master/company-settings', { method: 'PUT', body: form.values() }); toast('Company settings saved'); } catch (e) { toast(e.message, 'err'); }
    } }, 'Save settings');
    if (!can('admin')) btn.disabled = true;
    root.append(pageHead('Company settings', 'Shown on receipts and invoices'), h('div', { class: 'card card-pad' }, form.el, h('div', { style: { marginTop: '20px' } }, btn)));
  },
};

/* ---------------------------------------------------------------- PURCHASE */
PAGES.requisitions = resourcePage({
  title: 'Purchase requisitions', subtitle: 'Internal requests to buy — submitted for approval', url: '/api/purchase/requisitions', sort: 'id,desc',
  detailUrl: r => '/api/purchase/requisitions/' + r.id,
  filters: [{ name: 'status', label: 'All statuses', type: 'select', options: STATUS(['DRAFT', 'SUBMITTED', 'APPROVED', 'REJECTED', 'CONVERTED']) }],
  columns: [{ l: 'Number', k: 'docNo', t: 'strong' }, { l: 'Status', k: 'status', t: 'badge' }, { l: 'Requested by', k: 'requestedBy' }, { l: 'Required by', k: 'requiredDate', t: 'date' },
    { l: 'Items', fmt: r => r.items.length }, { l: 'Created', k: 'createdAt', t: 'datetime' }],
  creates: [{ label: 'New requisition', roles: 'purchase', run: reload => openForm({ title: 'New purchase requisition', submit: 'Create requisition',
    fields: [D('requiredDate', 'Required by'), T('remarks', 'Remarks'),
      { name: 'items', label: 'Items', type: 'lines', required: true, defaults: { quantity: 1 }, cols: [productCol, qtyCol, T('remarks', 'Note', { w: '1.4fr' })] }],
    onSubmit: submitTo('/api/purchase/requisitions', 'Requisition created', reload) }) }],
  actions: () => [
    act('Submit', r => `/api/purchase/requisitions/${r.id}/submit`, { roles: 'purchase', show: r => r.status === 'DRAFT' }),
    act('Approve', r => `/api/purchase/requisitions/${r.id}/approve`, { roles: 'purchaseApprove', show: r => r.status === 'SUBMITTED', confirm: 'Approve this requisition?' }),
    rejectAction('Reject', r => `/api/purchase/requisitions/${r.id}/reject`, 'purchaseApprove', r => r.status === 'SUBMITTED'),
  ],
});

async function rfqCompare(row, reload) {
  const [cmp, qs] = await Promise.all([api(`/api/purchase/rfqs/${row.id}/comparison`), api(`/api/purchase/quotations?rfqId=${row.id}`)]);
  let modal;
  const done = () => { modal.close(); reload(); };
  const body = [];
  if (!cmp.quotations.length) body.push(emptyState('No supplier quotations yet', 'file'));
  else {
    body.push(table([{ l: 'Quotation', k: 'docNo', t: 'strong' }, { l: 'Supplier', k: 'supplierName' }, { l: 'Valid until', k: 'validUntil', t: 'date' },
      { l: 'Total', k: 'total', t: 'money' }, { l: 'Status', k: 'status', t: 'badge' }, { l: '', fmt: r => (r.quotationId === cmp.lowestTotalQuotationId && cmp.quotations.length > 1 ? badge('Lowest') : '') }],
      cmp.quotations, { actions: r => {
        const out = [];
        if (r.status === 'RECEIVED' && can('purchaseApprove')) out.push(h('button', { class: 'btn sm ok', onclick: async () => {
          try { await api(`/api/purchase/quotations/${r.quotationId}/select`, { method: 'POST' }); toast('Quotation selected'); done(); } catch (e) { toast(e.message, 'err'); } } }, 'Select'));
        if (r.status === 'SELECTED' && can('purchase')) out.push(h('button', { class: 'btn sm ok', onclick: () => openForm({ title: 'Create purchase order', submit: 'Create PO',
          fields: [SEL('warehouseId', 'Receive into warehouse', 'warehouses', { required: true }), D('expectedDate', 'Expected delivery')],
          onSubmit: async v => { await api(`/api/purchase/orders/from-quotation/${r.quotationId}?warehouseId=${v.warehouseId}${v.expectedDate ? '&expectedDate=' + v.expectedDate : ''}`, { method: 'POST' });
            clearLookups(); toast('Purchase order created'); done(); } }) }, 'Create PO'));
        return out;
      } }));
    if (cmp.bestPerProduct.length) {
      body.push(h('div', { class: 'sec-title' }, 'Best price per product (after discount)'));
      body.push(table([{ l: 'Product', fmt: r => `${r.productCode} · ${r.productName}` }, { l: 'Best unit price', k: 'bestNetUnitPrice', t: 'money' }, { l: 'Supplier', k: 'supplierName' }], cmp.bestPerProduct));
    }
  }
  modal = openModal({ title: `Quotation comparison · ${row.docNo}`, wide: true, body });
}
async function addQuotation(row, reload) {
  const req = await api('/api/purchase/requisitions/' + row.requisitionId);
  openForm({ title: `Add supplier quotation · ${row.docNo}`, submit: 'Save quotation',
    fields: [{ name: 'supplierId', label: 'Supplier', type: 'select', options: row.suppliers.map(s => ({ v: s.id, l: s.name })), required: true }, D('validUntil', 'Valid until'), pricedLines('purchasePrice')],
    values: { items: req.items.map(i => ({ productId: i.productId, quantity: i.quantity })) },
    onSubmit: submitTo('/api/purchase/quotations', 'Quotation saved', reload, v => ({ ...v, rfqId: row.id })) });
}
PAGES.rfqs = resourcePage({
  title: 'RFQ & supplier quotations', subtitle: 'Ask suppliers for prices, compare, then raise a PO', url: '/api/purchase/rfqs', sort: 'id,desc',
  columns: [{ l: 'RFQ', k: 'docNo', t: 'strong' }, { l: 'Requisition', k: 'requisitionNo' }, { l: 'Status', k: 'status', t: 'badge' }, { l: 'Due', k: 'dueDate', t: 'date' },
    { l: 'Suppliers', fmt: r => h('div', { class: 'chips' }, r.suppliers.map(s => h('span', { class: 'chip-t' }, s.name))) }],
  creates: [{ label: 'New RFQ', roles: 'purchase', run: reload => openForm({ title: 'Create request for quotation', submit: 'Create RFQ',
    fields: [SEL('requisitionId', 'Approved requisition', 'approvedRequisitions', { required: true }), D('dueDate', 'Quotes due by'),
      { name: 'supplierIds', label: 'Suppliers to invite', type: 'multiselect', optionsFrom: 'suppliers', required: true }],
    onSubmit: submitTo('/api/purchase/rfqs', 'RFQ created', reload) }) }],
  actions: () => [
    { label: 'Add quote', roles: 'purchase', show: r => r.status === 'OPEN', form: (r, reload) => addQuotation(r, reload).catch(e => toast(e.message, 'err')) },
    { label: 'Compare', roles: null, cls: 'ok', form: (r, reload) => rfqCompare(r, reload).catch(e => toast(e.message, 'err')) },
  ],
});

function poForm(reload) {
  openForm({ title: 'New purchase order', submit: 'Create order', values: { orderDate: today() },
    fields: [SEL('supplierId', 'Supplier', 'suppliers', { required: true }), SEL('warehouseId', 'Receive into warehouse', 'warehouses', { required: true }),
      D('orderDate', 'Order date'), D('expectedDate', 'Expected delivery'),
      SEL('requisitionId', 'From approved requisition (optional)', 'approvedRequisitions', { onChange: (v, m, form) => { if (m && m.id) api('/api/purchase/requisitions/' + m.id).then(r => form.setLines('items', r.items.map(i => ({ productId: i.productId, quantity: i.quantity })))).catch(() => {}); } }),
      T('remarks', 'Remarks'), pricedLines('purchasePrice')],
    onSubmit: submitTo('/api/purchase/orders', 'Purchase order created', reload) });
}
function grnForm(reload, poId) {
  openForm({ title: 'Receive goods (GRN)', subtitle: 'Only accepted quantity is added to stock. Damaged goods are tracked separately.', submit: 'Post GRN', values: { purchaseOrderId: poId || null, receiptDate: today() },
    fields: [SEL('purchaseOrderId', 'Purchase order', 'receivablePOs', { required: true, onChange: async (v, m, form) => {
        const po = await api('/api/purchase/orders/' + v);
        form.setLines('items', po.items.filter(i => i.pendingQty > 0).map(i => ({ poItemId: i.id, product: `${i.productCode} · ${i.productName}`, pending: i.pendingQty, acceptedQty: i.pendingQty, damagedQty: 0, rejectedQty: 0 })));
      } }),
      T('referenceNo', 'Supplier delivery / challan no.', { required: true }), D('receiptDate', 'Receipt date'), T('remarks', 'Remarks'),
      { name: 'items', label: 'Received quantities', type: 'lines', fixed: true, required: true, startWith: 0, cols: [
        { name: 'poItemId', type: 'hidden' }, { name: 'product', label: 'Product', type: 'static', w: '2fr' }, { name: 'pending', label: 'Pending', type: 'static', w: '70px' },
        { name: 'acceptedQty', label: 'Accepted', type: 'number', w: '90px', min: 0 }, { name: 'damagedQty', label: 'Damaged', type: 'number', w: '90px', min: 0 },
        { name: 'rejectedQty', label: 'Rejected', type: 'number', w: '90px', min: 0 }, { name: 'batchNo', label: 'Batch', type: 'text', w: '110px' }, { name: 'expiryDate', label: 'Expiry', type: 'date', w: '140px' }] }],
    onSubmit: submitTo('/api/purchase/grns', 'GRN posted — stock updated', reload, v => ({ ...v, items: v.items.filter(i => (i.acceptedQty || 0) + (i.damagedQty || 0) + (i.rejectedQty || 0) > 0).map(i => ({ ...i, acceptedQty: i.acceptedQty || 0, damagedQty: i.damagedQty || 0, rejectedQty: i.rejectedQty || 0 })) })) });
}
PAGES['purchase-orders'] = resourcePage({
  title: 'Purchase orders', subtitle: 'Orders placed with suppliers', url: '/api/purchase/orders', sort: 'id,desc', detailUrl: r => '/api/purchase/orders/' + r.id,
  filters: [{ name: 'status', label: 'All statuses', type: 'select', options: STATUS(['DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CLOSED', 'REJECTED', 'CANCELLED']) }],
  columns: [{ l: 'PO', k: 'docNo', t: 'strong' }, { l: 'Supplier', k: 'supplierName' }, { l: 'Warehouse', k: 'warehouseName' }, { l: 'Order date', k: 'orderDate', t: 'date' },
    { l: 'Status', k: 'status', t: 'badge' }, { l: 'Total', k: 'total', t: 'money' }],
  creates: [{ label: 'New purchase order', roles: 'purchase', run: poForm }],
  actions: () => [
    act('Submit', r => `/api/purchase/orders/${r.id}/submit`, { roles: 'purchase', show: r => r.status === 'DRAFT' }),
    act('Approve', r => `/api/purchase/orders/${r.id}/approve`, { roles: 'purchaseApprove', show: r => r.status === 'PENDING_APPROVAL', confirm: r => `Approve ${r.docNo} for ${money(r.total)}?` }),
    rejectAction('Reject', r => `/api/purchase/orders/${r.id}/reject`, 'purchaseApprove', r => r.status === 'PENDING_APPROVAL'),
    { label: 'Receive', roles: 'receiving', show: r => ['APPROVED', 'PARTIALLY_RECEIVED'].includes(r.status), form: (r, reload) => grnForm(reload, r.id) },
    act('Close', r => `/api/purchase/orders/${r.id}/close`, { roles: 'purchaseApprove', show: r => r.status === 'PARTIALLY_RECEIVED', confirm: 'Stop waiting for the pending quantity?' }),
    act('Cancel', r => `/api/purchase/orders/${r.id}/cancel`, { cls: 'bad', roles: 'purchaseApprove', show: r => ['DRAFT', 'PENDING_APPROVAL', 'APPROVED'].includes(r.status), confirm: r => `Cancel ${r.docNo}?` }),
  ],
});
PAGES.grns = resourcePage({
  title: 'Goods receipt notes', subtitle: 'Accepted quantity flows into inventory automatically', url: '/api/purchase/grns', sort: 'id,desc', detailUrl: r => '/api/purchase/grns/' + r.id,
  columns: [{ l: 'GRN', k: 'docNo', t: 'strong' }, { l: 'Purchase order', k: 'purchaseOrderNo' }, { l: 'Delivery ref', k: 'referenceNo' }, { l: 'Received on', k: 'receiptDate', t: 'date' },
    { l: 'Invoiced', k: 'invoiced', fmt: r => badge(r.invoiced ? 'Yes' : 'No') }],
  creates: [{ label: 'Receive goods', roles: 'receiving', run: reload => grnForm(reload) }],
  actions: () => [act('Create invoice', r => `/api/purchase/invoices/from-grn/${r.id}`, { roles: 'purchaseBilling', show: r => !r.invoiced, subtitle: r => r.docNo,
    fields: [T('supplierInvoiceNo', 'Supplier invoice number', { required: true }), D('invoiceDate', 'Invoice date'), D('dueDate', 'Due date', { hint: 'Leave empty to use supplier payment terms' })], values: () => ({ invoiceDate: today() }), done: 'Purchase invoice created' })],
});
function payForm(kind, reload, preset = {}) {
  const sup = kind === 'supplier';
  const idName = sup ? 'supplierId' : 'customerId';
  const invoiceUrl = id => sup ? `/api/purchase/invoices?supplierId=${id}&size=200&sort=id,desc` : `/api/sales/invoices?customerId=${id}&size=200&sort=id,desc`;
  openForm({ title: sup ? 'Record supplier payment' : 'Collect customer payment', submit: sup ? 'Record payment' : 'Record collection',
    subtitle: 'Choose an invoice to settle, or leave it empty for an advance', values: { method: 'CASH', paymentDate: today(), ...preset },
    fields: [SEL(idName, sup ? 'Supplier' : 'Customer', sup ? 'suppliers' : 'customers', { required: true, onChange: async (v, m, form) => {
        const list = asList(await api(invoiceUrl(v))).filter(i => Number(i.balance) > 0).map(i => ({ v: i.id, l: `${i.docNo} · balance ${money(i.balance)}`, meta: i }));
        form.setOptions('invoiceId', list);
      } }),
      { name: 'invoiceId', label: 'Against invoice (optional)', type: 'select', options: [], onChange: (v, m, form) => { if (m) form.set('amount', m.balance); } },
      N('amount', 'Amount (₹)', { required: true }), { name: 'method', label: 'Payment method', type: 'select', options: METHOD_OPTIONS, required: true },
      D('paymentDate', 'Date'), T('referenceNo', 'Reference / UTR / cheque no.'), T('remarks', 'Remarks', { full: true })],
    onSubmit: submitTo(sup ? '/api/payments/supplier' : '/api/payments/customer', 'Payment recorded', reload) });
}
PAGES['purchase-invoices'] = resourcePage({
  title: 'Purchase invoices', subtitle: 'Supplier bills with GST', url: '/api/purchase/invoices', sort: 'id,desc', detailUrl: r => '/api/purchase/invoices/' + r.id,
  filters: [{ name: 'supplierId', label: 'All suppliers', type: 'select', optionsFrom: 'suppliers' }],
  columns: [{ l: 'Invoice', k: 'docNo', t: 'strong' }, { l: 'Supplier inv. no', k: 'supplierInvoiceNo' }, { l: 'Supplier', k: 'supplierName' }, { l: 'Date', k: 'invoiceDate', t: 'date' },
    { l: 'Due', k: 'dueDate', t: 'date' }, { l: 'Status', k: 'status', t: 'badge' }, { l: 'Total', k: 'total', t: 'money' }, { l: 'Balance', k: 'balance', t: 'money' }],
  actions: () => [{ label: 'Pay', roles: 'finance', show: r => Number(r.balance) > 0, form: (r, reload) => payForm('supplier', reload, { supplierId: r.supplierId, invoiceId: r.id, amount: r.balance }) }],
});
PAGES['purchase-returns'] = resourcePage({
  title: 'Purchase returns', subtitle: 'Goods sent back to suppliers (stock reduces, supplier balance is credited)', url: '/api/purchase/returns', sort: 'id,desc',
  columns: [{ l: 'Return', k: 'docNo', t: 'strong' }, { l: 'Supplier', k: 'supplierName' }, { l: 'Date', k: 'returnDate', t: 'date' }, { l: 'Reason', k: 'reason' }, { l: 'Credit', k: 'totalAmount', t: 'money' }],
  creates: [{ label: 'New return', roles: 'purchase', run: reload => openForm({ title: 'New purchase return', submit: 'Post return',
    fields: [SEL('supplierId', 'Supplier', 'suppliers', { required: true }), SEL('warehouseId', 'Return from warehouse', 'warehouses', { required: true }), T('reason', 'Reason', { required: true, full: true }), returnLines('purchasePrice')],
    onSubmit: submitTo('/api/purchase/returns', 'Purchase return posted', reload) }) }],
});

/* ---------------------------------------------------------------- INVENTORY */
const WH_FILTER = { name: 'warehouseId', label: 'All warehouses', type: 'select', optionsFrom: 'warehouses' };
const PR_FILTER = { name: 'productId', label: 'All products', type: 'select', optionsFrom: 'products' };
PAGES.stock = resourcePage({
  title: 'Stock on hand', subtitle: 'Physical, reserved and available quantity per warehouse', url: '/api/inventory/stock', filters: [PR_FILTER, WH_FILTER], noDetail: true, size: 15,
  columns: [{ l: 'Product', fmt: r => h('div', null, h('span', { class: 'strong' }, r.productName), h('span', { class: 'sub' }, r.productCode)) }, { l: 'Warehouse', k: 'warehouseName' },
    { l: 'Physical', k: 'physicalQty', t: 'num' }, { l: 'Reserved', k: 'reservedQty', t: 'num' },
    { l: 'Available', k: 'availableQty', fmt: r => h('span', { class: r.availableQty <= 0 ? 'neg' : 'pos' }, num(r.availableQty)) }, { l: 'Damaged', k: 'damagedQty', t: 'num' },
    { l: 'Avg cost', k: 'avgCost', t: 'money' }, { l: 'Value', k: 'stockValue', t: 'money' }],
});
PAGES.ledger = resourcePage({
  title: 'Stock ledger', subtitle: 'Every stock movement — immutable audit trail', url: '/api/inventory/ledger', noDetail: true, size: 15,
  filters: [PR_FILTER, WH_FILTER, { name: 'type', label: 'All movement types', type: 'select', options: STATUS(['PURCHASE_RECEIPT', 'PURCHASE_DAMAGED', 'SALES_DELIVERY', 'PURCHASE_RETURN', 'SALES_RETURN', 'STOCK_TRANSFER_IN', 'STOCK_TRANSFER_OUT', 'STOCK_ADJUSTMENT', 'RESERVATION', 'RESERVATION_RELEASE']) },
    { name: 'from', label: 'From', type: 'date' }, { name: 'to', label: 'To', type: 'date' }],
  columns: [{ l: 'When', k: 'date', t: 'datetime' }, { l: 'Product', fmt: r => h('div', null, h('span', { class: 'strong' }, r.productName), h('span', { class: 'sub' }, r.productCode)) }, { l: 'Warehouse', k: 'warehouse' },
    { l: 'Type', k: 'type', t: 'badge' }, { l: 'Physical', k: 'physicalChange', t: 'delta' }, { l: 'Reserved', k: 'reservedChange', t: 'delta' }, { l: 'Damaged', k: 'damagedChange', t: 'delta' },
    { l: 'Balance', k: 'physicalAfter', t: 'num' }, { l: 'Reference', k: 'referenceNo' }, { l: 'By', k: 'createdBy' }],
});
PAGES.adjustments = resourcePage({
  title: 'Stock adjustments', subtitle: 'Manual corrections and physical stock verification', url: '/api/inventory/adjustments', sort: 'id,desc',
  columns: [{ l: 'Number', k: 'docNo', t: 'strong' }, { l: 'Warehouse', k: 'warehouseName' }, { l: 'Type', k: 'type', t: 'badge' }, { l: 'Reason', k: 'reason' }, { l: 'Created', k: 'createdAt', t: 'datetime' }, { l: 'By', k: 'createdBy' }],
  creates: [
    { label: 'New adjustment', roles: 'inventory', run: reload => openForm({ title: 'Stock adjustment', subtitle: 'Use a negative quantity to reduce stock', submit: 'Post adjustment',
      fields: [SEL('warehouseId', 'Warehouse', 'warehouses', { required: true }), T('reason', 'Reason', { required: true }),
        { name: 'items', label: 'Items', type: 'lines', required: true, cols: [productCol, N('quantityChange', 'Qty change (+/−)', { required: true, w: '160px', step: 1 })] }],
      onSubmit: submitTo('/api/inventory/adjustments', 'Adjustment posted', reload) }) },
    { label: 'Physical count', icon: 'clipboard', roles: 'inventory', run: reload => openForm({ title: 'Physical stock verification', subtitle: 'Enter what you counted — the system posts the difference', submit: 'Post count',
      fields: [SEL('warehouseId', 'Warehouse', 'warehouses', { required: true }), T('remarks', 'Remarks'),
        { name: 'items', label: 'Counted items', type: 'lines', required: true, cols: [productCol, N('countedQty', 'Counted qty', { required: true, w: '160px', min: 0, step: 1 })] }],
      onSubmit: submitTo('/api/inventory/physical-verification', 'Stock count posted', reload) }) },
  ],
});
PAGES.transfers = resourcePage({
  title: 'Warehouse transfers', subtitle: 'Move stock between warehouses atomically', url: '/api/inventory/transfers', sort: 'id,desc',
  columns: [{ l: 'Number', k: 'docNo', t: 'strong' }, { l: 'From', k: 'fromWarehouse' }, { l: 'To', k: 'toWarehouse' }, { l: 'Date', k: 'transferDate', t: 'date' }, { l: 'Remarks', k: 'remarks' }],
  creates: [{ label: 'New transfer', roles: 'inventory', run: reload => openForm({ title: 'Stock transfer', submit: 'Transfer stock',
    fields: [SEL('fromWarehouseId', 'From warehouse', 'warehouses', { required: true }), SEL('toWarehouseId', 'To warehouse', 'warehouses', { required: true }), T('remarks', 'Remarks', { full: true }),
      { name: 'items', label: 'Items', type: 'lines', required: true, defaults: { quantity: 1 }, cols: [productCol, qtyCol] }],
    onSubmit: submitTo('/api/inventory/transfers', 'Transfer completed', reload) }) }],
});
const alertCols = [{ l: 'Product', fmt: r => h('div', null, h('span', { class: 'strong' }, r.productName), h('span', { class: 'sub' }, r.productCode)) }, { l: 'Physical', k: 'physicalQty', t: 'num' }, { l: 'Reserved', k: 'reservedQty', t: 'num' },
  { l: 'Available', k: 'availableQty', t: 'num' }, { l: 'Minimum', k: 'minStockLevel', t: 'num' }, { l: 'Reorder at', k: 'reorderLevel', t: 'num' }];
PAGES.alerts = {
  title: 'Stock alerts', subtitle: 'Items that need your attention',
  async render(root) {
    const [low, out] = await Promise.all([api('/api/inventory/alerts/low-stock'), api('/api/inventory/alerts/out-of-stock')]);
    root.append(pageHead('Stock alerts', 'Items that need your attention'), h('div', { class: 'grid g2' },
      h('div', { class: 'card' }, h('div', { class: 'card-title' }, badge('Low'), `Low stock (${low.length})`), low.length ? table(alertCols, low) : emptyState('All good — nothing is running low', 'check')),
      h('div', { class: 'card' }, h('div', { class: 'card-title' }, badge('Out'), `Out of stock (${out.length})`), out.length ? table(alertCols, out) : emptyState('Nothing is out of stock', 'check'))));
  },
};
PAGES.batches = {
  title: 'Batches & expiry', subtitle: 'Batch-wise stock, consumed first-expiry-first-out',
  async render(root) {
    const body = h('div');
    const days = makeControl({ type: 'number', placeholder: 'Days' }, 90), prod = makeControl({ type: 'select', optionsFrom: 'products', placeholder: 'All products (expiring soon)' }, null);
    const cols = [{ l: 'Product', fmt: r => `${r.productCode} · ${r.productName}` }, { l: 'Warehouse', k: 'warehouse' }, { l: 'Batch', k: 'batchNo', t: 'strong' }, { l: 'Expiry', k: 'expiryDate', t: 'date' }, { l: 'Qty', k: 'quantity', t: 'num' }];
    async function run() {
      body.replaceChildren(skeleton(4));
      try {
        const pid = prod.get();
        const rows = pid ? await api('/api/inventory/batches?productId=' + pid) : await api('/api/inventory/batches/expiring?days=' + (days.get() || 90));
        body.replaceChildren(rows.length ? table(cols, rows) : emptyState('No batches found', 'layers'));
      } catch (e) { body.replaceChildren(h('div', { class: 'empty' }, e.message)); }
    }
    days.on(run); prod.on(run);
    root.append(pageHead('Batches & expiry', 'Batch-wise stock, consumed first-expiry-first-out'),
      h('div', { class: 'card' }, h('div', { class: 'toolbar' }, h('div', { class: 'filters' }, prod.el, h('div', { style: { width: '160px' } }, days.el), h('span', { class: 'muted' }, 'days to expiry'))), body));
    run();
  },
};
PAGES.valuation = {
  title: 'Inventory valuation', subtitle: 'Weighted-average cost × quantity on hand',
  async render(root) {
    const v = await api('/api/inventory/valuation');
    root.append(pageHead('Inventory valuation', 'Weighted-average cost × quantity on hand'),
      h('div', { class: 'grid g3', style: { marginBottom: '18px' } }, kpiCard('Total inventory value', money(v.totalValue), 'dollar', 'indigo'), kpiCard('Products in stock', num(v.rows.length), 'box', 'emerald')),
      h('div', { class: 'card' }, v.rows.length ? table([{ l: 'Product', fmt: r => `${r.productCode} · ${r.productName}` }, { l: 'Quantity', k: 'quantity', t: 'num' }, { l: 'Avg cost', k: 'avgCost', t: 'money' }, { l: 'Value', k: 'value', t: 'money' }], v.rows) : emptyState('No stock on hand', 'box')));
  },
};

/* ---------------------------------------------------------------- SALES */
function soForm(reload) {
  openForm({ title: 'New sales order', submit: 'Create order', values: { orderDate: today() },
    fields: [SEL('customerId', 'Customer', 'customers', { required: true }), SEL('warehouseId', 'Deliver from warehouse', 'warehouses', { required: true }),
      D('orderDate', 'Order date'), D('expectedDeliveryDate', 'Expected delivery'), T('remarks', 'Remarks', { full: true }), pricedLines('sellingPrice')],
    onSubmit: submitTo('/api/sales/orders', 'Sales order created', reload) });
}
function deliveryForm(reload, soId) {
  openForm({ title: 'Delivery challan', subtitle: 'Delivery reduces physical stock and releases the reservation', submit: 'Post delivery', values: { salesOrderId: soId || null, deliveryDate: today() },
    fields: [SEL('salesOrderId', 'Sales order', 'deliverableSOs', { required: true, onChange: async (v, m, form) => {
        const so = await api('/api/sales/orders/' + v);
        form.setLines('items', so.items.filter(i => i.reservedQty > 0).map(i => ({ soItemId: i.id, product: `${i.productCode} · ${i.productName}`, pending: i.reservedQty, quantity: i.reservedQty })));
      } }), D('deliveryDate', 'Delivery date'), T('remarks', 'Remarks / vehicle', { full: true }),
      { name: 'items', label: 'Quantities to deliver', type: 'lines', fixed: true, required: true, startWith: 0, cols: [
        { name: 'soItemId', type: 'hidden' }, { name: 'product', label: 'Product', type: 'static', w: '2fr' }, { name: 'pending', label: 'Reserved', type: 'static', w: '90px' }, { name: 'quantity', label: 'Deliver now', type: 'number', w: '120px', min: 0 }] }],
    onSubmit: submitTo('/api/sales/deliveries', 'Delivery posted — stock reduced', reload, v => ({ ...v, items: v.items.filter(i => (i.quantity || 0) > 0) })) });
}
PAGES['sales-quotations'] = resourcePage({
  title: 'Sales quotations', subtitle: 'Price offers to customers', url: '/api/sales/quotations', sort: 'id,desc',
  columns: [{ l: 'Quotation', k: 'docNo', t: 'strong' }, { l: 'Customer', k: 'customerName' }, { l: 'Valid until', k: 'validUntil', t: 'date' }, { l: 'Status', k: 'status', t: 'badge' }, { l: 'Total', k: 'total', t: 'money' }],
  creates: [{ label: 'New quotation', roles: 'sales', run: reload => openForm({ title: 'New sales quotation', submit: 'Create quotation',
    fields: [SEL('customerId', 'Customer', 'customers', { required: true }), D('validUntil', 'Valid until'), T('remarks', 'Remarks', { full: true }), pricedLines('sellingPrice')],
    onSubmit: submitTo('/api/sales/quotations', 'Quotation created', reload) }) }],
  actions: () => [
    act('Send', r => `/api/sales/quotations/${r.id}/send`, { roles: 'sales', show: r => r.status === 'DRAFT' }),
    act('Accept', r => `/api/sales/quotations/${r.id}/accept`, { roles: 'sales', show: r => ['DRAFT', 'SENT'].includes(r.status) }),
    act('Reject', r => `/api/sales/quotations/${r.id}/reject`, { cls: 'bad', roles: 'sales', show: r => r.status === 'SENT' }),
    act('Convert to order', null, { roles: 'sales', show: r => ['ACCEPTED', 'SENT'].includes(r.status), url: (r, v) => `/api/sales/quotations/${r.id}/convert?warehouseId=${v.warehouseId}`,
      fields: [SEL('warehouseId', 'Deliver from warehouse', 'warehouses', { required: true })], body: () => undefined, done: 'Converted to sales order' }),
  ],
});
PAGES['sales-orders'] = resourcePage({
  title: 'Sales orders', subtitle: 'Approval checks credit limit and reserves stock', url: '/api/sales/orders', sort: 'id,desc', detailUrl: r => '/api/sales/orders/' + r.id,
  filters: [{ name: 'status', label: 'All statuses', type: 'select', options: STATUS(['DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'PARTIALLY_DELIVERED', 'DELIVERED', 'CLOSED', 'REJECTED', 'CANCELLED']) }],
  columns: [{ l: 'Order', k: 'docNo', t: 'strong' }, { l: 'Customer', k: 'customerName' }, { l: 'Warehouse', k: 'warehouseName' }, { l: 'Date', k: 'orderDate', t: 'date' }, { l: 'Status', k: 'status', t: 'badge' }, { l: 'Total', k: 'total', t: 'money' }],
  creates: [{ label: 'New sales order', roles: 'sales', run: soForm }],
  actions: () => [
    act('Submit', r => `/api/sales/orders/${r.id}/submit`, { roles: 'sales', show: r => r.status === 'DRAFT' }),
    act('Approve', r => `/api/sales/orders/${r.id}/approve`, { roles: 'salesApprove', show: r => r.status === 'PENDING_APPROVAL', confirm: r => `Approve ${r.docNo}? Stock will be reserved.` }),
    rejectAction('Reject', r => `/api/sales/orders/${r.id}/reject`, 'salesApprove', r => r.status === 'PENDING_APPROVAL'),
    { label: 'Deliver', roles: 'delivering', show: r => ['APPROVED', 'PARTIALLY_DELIVERED'].includes(r.status), form: (r, reload) => deliveryForm(reload, r.id) },
    act('Close', r => `/api/sales/orders/${r.id}/close`, { roles: 'salesApprove', show: r => r.status === 'PARTIALLY_DELIVERED', confirm: 'Stop delivering the remaining quantity? The reservation is released.' }),
    act('Cancel', r => `/api/sales/orders/${r.id}/cancel`, { cls: 'bad', roles: 'salesApprove', show: r => ['DRAFT', 'PENDING_APPROVAL', 'APPROVED'].includes(r.status), confirm: r => `Cancel ${r.docNo}?` }),
  ],
});
PAGES.deliveries = resourcePage({
  title: 'Delivery challans', subtitle: 'Goods dispatched to customers', url: '/api/sales/deliveries', sort: 'id,desc', detailUrl: r => '/api/sales/deliveries/' + r.id,
  columns: [{ l: 'Challan', k: 'docNo', t: 'strong' }, { l: 'Sales order', k: 'salesOrderNo' }, { l: 'Date', k: 'deliveryDate', t: 'date' }, { l: 'Invoiced', k: 'invoiced', fmt: r => badge(r.invoiced ? 'Yes' : 'No') }],
  creates: [{ label: 'New delivery', roles: 'delivering', run: reload => deliveryForm(reload) }],
  actions: () => [act('Create invoice', r => `/api/sales/invoices/from-delivery/${r.id}`, { roles: 'salesBilling', show: r => !r.invoiced, subtitle: r => r.docNo,
    fields: [D('invoiceDate', 'Invoice date'), D('dueDate', 'Due date', { hint: 'Leave empty to use customer payment terms' })], values: () => ({ invoiceDate: today() }), done: 'Sales invoice created' })],
});
PAGES['sales-invoices'] = resourcePage({
  title: 'Sales invoices', subtitle: 'Tax invoices — click a row to view and print', url: '/api/sales/invoices', sort: 'id,desc', detailUrl: r => '/api/sales/invoices/' + r.id,
  filters: [{ name: 'customerId', label: 'All customers', type: 'select', optionsFrom: 'customers' }],
  columns: [{ l: 'Invoice', k: 'docNo', t: 'strong' }, { l: 'Customer', k: 'customerName' }, { l: 'Date', k: 'invoiceDate', t: 'date' }, { l: 'Due', k: 'dueDate', t: 'date' },
    { l: 'Status', k: 'status', t: 'badge' }, { l: 'Total', k: 'total', t: 'money' }, { l: 'Balance', k: 'balance', t: 'money' }],
  actions: () => [{ label: 'Collect', roles: 'finance', show: r => Number(r.balance) > 0, form: (r, reload) => payForm('customer', reload, { customerId: r.customerId, invoiceId: r.id, amount: r.balance }) }],
});
PAGES['sales-returns'] = resourcePage({
  title: 'Sales returns', subtitle: 'Goods returned by customers (stock increases, customer balance is credited)', url: '/api/sales/returns', sort: 'id,desc',
  columns: [{ l: 'Return', k: 'docNo', t: 'strong' }, { l: 'Customer', k: 'customerName' }, { l: 'Date', k: 'returnDate', t: 'date' }, { l: 'Reason', k: 'reason' }, { l: 'Credit', k: 'totalAmount', t: 'money' }],
  creates: [{ label: 'New return', roles: 'sales', run: reload => openForm({ title: 'New sales return', submit: 'Post return',
    fields: [SEL('customerId', 'Customer', 'customers', { required: true }), SEL('warehouseId', 'Return into warehouse', 'warehouses', { required: true }), T('reason', 'Reason', { required: true, full: true }), returnLines('sellingPrice')],
    onSubmit: submitTo('/api/sales/returns', 'Sales return posted', reload) }) }],
});

/* ---------------------------------------------------------------- PAYMENTS */
const payCols = [{ l: 'Number', k: 'docNo', t: 'strong' }, { l: 'Party', k: 'partyName' }, { l: 'Against', fmt: r => r.advance ? badge('Advance') : r.invoiceNo }, { l: 'Amount', k: 'amount', t: 'money' },
  { l: 'Method', k: 'method', t: 'badge' }, { l: 'Date', k: 'paymentDate', t: 'date' }, { l: 'Reference', k: 'referenceNo' }];
PAGES['supplier-payments'] = resourcePage({
  title: 'Supplier payments', subtitle: 'Money paid to suppliers — advance, partial and full', url: '/api/payments/supplier', sort: 'id,desc',
  filters: [{ name: 'supplierId', label: 'All suppliers', type: 'select', optionsFrom: 'suppliers' }], columns: payCols,
  creates: [{ label: 'Record payment', roles: 'finance', run: reload => payForm('supplier', reload) }],
});
function showReceipt(r) {
  const body = h('div', null,
    h('div', { style: { textAlign: 'center', marginBottom: '14px' } }, h('h2', null, r.companyName || 'Receipt'), h('p', { class: 'muted' }, [r.companyAddress, r.companyGst && 'GST: ' + r.companyGst].filter(Boolean).join(' · '))),
    h('dl', { class: 'detail-grid' }, [['Receipt no.', r.receiptNo], ['Date', fdate(r.date)], ['Received from', r.customerName], ['Invoice', r.invoiceNo || 'Advance'],
      ['Method', String(r.method).replace(/_/g, ' ')], ['Reference', r.referenceNo || '—']].map(([k, v]) => h('div', null, h('dt', null, k), h('dd', null, v)))),
    h('div', { class: 'card card-pad', style: { textAlign: 'center' } }, h('div', { class: 'muted' }, 'Amount received'), h('div', { style: { fontSize: '32px', fontWeight: 800 } }, money(r.amount)),
      h('div', { class: 'muted' }, 'Customer outstanding after this receipt: ' + money(r.customerOutstandingAfter))));
  openModal({ title: 'Payment receipt', className: 'print-area', body, footer: [h('button', { class: 'btn', onclick: () => window.print() }, icon('printer', 16), 'Print')] });
}
PAGES['customer-payments'] = resourcePage({
  title: 'Customer collections', subtitle: 'Money received from customers — advance, partial and full', url: '/api/payments/customer', sort: 'id,desc',
  filters: [{ name: 'customerId', label: 'All customers', type: 'select', optionsFrom: 'customers' }], columns: payCols, noDetail: true,
  creates: [{ label: 'Record collection', roles: 'finance', run: reload => payForm('customer', reload) }],
  actions: () => [{ label: 'Receipt', roles: null, form: r => api(`/api/payments/customer/${r.id}/receipt`).then(showReceipt).catch(e => toast(e.message, 'err')) }],
});
PAGES.outstanding = {
  title: 'Outstanding balances', subtitle: 'Who owes whom — with overdue invoices',
  async render(root) {
    let kind = 'customer';
    const body = h('div');
    const party = makeControl({ type: 'select', optionsFrom: 'customers', placeholder: 'Select customer…' }, null);
    const tabs = h('div', { class: 'filters' });
    const typeSel = makeControl({ type: 'select', options: [{ v: 'customer', l: 'Customer (receivable)' }, { v: 'supplier', l: 'Supplier (payable)' }], placeholder: 'Type' }, 'customer');
    typeSel.setOptions([{ v: 'customer', l: 'Customer (receivable)' }, { v: 'supplier', l: 'Supplier (payable)' }]); typeSel.set('customer');
    async function run() {
      const id = party.get();
      if (!id) { body.replaceChildren(emptyState('Select a party to see the balance', 'activity')); return; }
      body.replaceChildren(skeleton(4));
      try {
        const d = await api(`/api/payments/${kind}-outstanding/${id}`);
        body.replaceChildren(
          h('div', { class: 'grid g4', style: { marginBottom: '18px' } }, kpiCard('Outstanding', money(d.outstanding), 'activity', d.outstanding > 0 ? 'rose' : 'emerald', d.outstanding < 0 ? 'Advance / credit balance' : ''),
            kpiCard('Invoiced', money(d.totalInvoiced), 'file', 'indigo'), kpiCard('Paid', money(d.totalPaid), 'check', 'emerald'), kpiCard('Opening balance', money(d.openingBalance), 'book', 'sky')),
          h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Open invoices'),
            d.openInvoices.length ? table([{ l: 'Invoice', k: 'docNo', t: 'strong' }, { l: 'Date', k: 'invoiceDate', t: 'date' }, { l: 'Due', k: 'dueDate', t: 'date' }, { l: 'Total', k: 'total', t: 'money' },
              { l: 'Paid', k: 'paid', t: 'money' }, { l: 'Balance', k: 'balance', t: 'money' }, { l: 'Overdue', fmt: r => (r.overdueDays > 0 ? badge('Overdue ' + r.overdueDays + 'd') : badge('Not due')) }], d.openInvoices,
              { actions: r => (can('finance') ? [h('button', { class: 'btn sm ok', onclick: () => payForm(kind, run, kind === 'customer' ? { customerId: d.partyId, invoiceId: r.invoiceId, amount: r.balance } : { supplierId: d.partyId, invoiceId: r.invoiceId, amount: r.balance }) }, kind === 'customer' ? 'Collect' : 'Pay')] : []) })
              : emptyState('No open invoices', 'check')));
      } catch (e) { body.replaceChildren(h('div', { class: 'empty' }, e.message)); }
    }
    typeSel.on(v => { kind = v || 'customer'; party.setOptions([]); lookup(kind === 'customer' ? 'customers' : 'suppliers').then(o => { party.setOptions(o); party.set(null); run(); }); });
    lookup('customers').then(o => party.setOptions(o));
    party.on(run);
    root.append(pageHead('Outstanding balances', 'Who owes whom — with overdue invoices'), h('div', { class: 'card', style: { marginBottom: '18px' } }, h('div', { class: 'toolbar' }, h('div', { class: 'filters' }, typeSel.el, party.el))), body);
    run();
  },
};

/* ---------------------------------------------------------------- REPORTS */
const GRAD = { indigo: ['#6366f1', '#8b5cf6'], emerald: ['#10b981', '#34d399'], orange: ['#f97316', '#fb923c'], sky: ['#0ea5e9', '#38bdf8'], rose: ['#f43f5e', '#fb7185'], amber: ['#f59e0b', '#fbbf24'], violet: ['#8b5cf6', '#c084fc'] };
function kpiCard(label, value, ic, color = 'indigo', sub) {
  const g = GRAD[color];
  return h('div', { class: 'card kpi', style: { '--glow': g[0] + '22' } }, h('div', { class: 'k-ico', style: { background: `linear-gradient(135deg,${g[0]},${g[1]})`, boxShadow: `0 8px 18px ${g[0]}55` } }, icon(ic, 22)),
    h('div', { class: 'k-label' }, label), h('div', { class: 'k-val' }, value), sub ? h('div', { class: 'k-sub' }, sub) : null);
}
function reportPage({ title, subtitle, url, dated, build, filters }) {
  return {
    title, subtitle,
    async render(root) {
      const body = h('div');
      const from = makeControl({ type: 'date' }, monthStart()), to = makeControl({ type: 'date' }, today());
      const extra = (filters || []).map(f => makeControl({ ...f, placeholder: f.label }, null));
      async function run() {
        body.replaceChildren(skeleton(5));
        try {
          const qs = new URLSearchParams();
          if (dated) { qs.set('from', from.get() || monthStart()); qs.set('to', to.get() || today()); }
          (filters || []).forEach((f, i) => { const v = extra[i].get(); if (v != null) qs.set(f.name, v); });
          body.replaceChildren(build(await api(url + (qs.toString() ? '?' + qs : ''))));
        } catch (e) { body.replaceChildren(h('div', { class: 'card empty' }, h('b', null, 'Could not load report'), h('p', null, e.message))); }
      }
      const bar = h('div', { class: 'toolbar' }, h('div', { class: 'filters' },
        dated ? [h('span', { class: 'muted' }, 'From'), from.el, h('span', { class: 'muted' }, 'to'), to.el] : null, extra.map(e => e.el)),
        h('span', { class: 'spacer' }), h('button', { class: 'btn primary sm', onclick: run }, 'Run report'), h('button', { class: 'btn sm', onclick: () => window.print() }, icon('printer', 14), 'Print'));
      extra.forEach(e => e.on(run));
      root.append(pageHead(title, subtitle), h('div', { class: 'card print-area' }, bar, body));
      run();
    },
  };
}
const docRowCols = [{ l: 'Number', k: 'docNo', t: 'strong' }, { l: 'Date', k: 'date', t: 'date' }, { l: 'Party', k: 'party' }, { l: 'Subtotal', k: 'subtotal', t: 'money' }, { l: 'Discount', k: 'discount', t: 'money' },
  { l: 'GST', k: 'tax', t: 'money' }, { l: 'Total', k: 'total', t: 'money' }, { l: 'Paid', k: 'paid', t: 'money' }, { l: 'Status', k: 'status', t: 'badge' }];
const docReport = d => h('div', null, h('div', { class: 'grid g3', style: { padding: '18px' } }, kpiCard('Total', money(d.totalAmount), 'dollar', 'indigo'), kpiCard('GST', money(d.totalTax), 'percent', 'amber'), kpiCard('Paid', money(d.totalPaid), 'check', 'emerald')),
  d.rows.length ? table(docRowCols, d.rows) : emptyState('No documents in this period', 'file'));
PAGES['r-purchases'] = reportPage({ title: 'Purchase report', subtitle: 'Date-wise purchase invoices', url: '/api/reports/purchases', dated: true, build: docReport });
PAGES['r-sales'] = reportPage({ title: 'Sales report', subtitle: 'Date-wise sales invoices', url: '/api/reports/sales', dated: true, build: docReport });
PAGES['r-stock'] = reportPage({ title: 'Stock report', subtitle: 'Current stock by product and warehouse', url: '/api/reports/stock', filters: [WH_FILTER],
  build: rows => (rows.length ? table([{ l: 'Product', fmt: r => `${r.productCode} · ${r.productName}` }, { l: 'Warehouse', k: 'warehouseName' }, { l: 'Physical', k: 'physicalQty', t: 'num' }, { l: 'Reserved', k: 'reservedQty', t: 'num' },
    { l: 'Available', k: 'availableQty', t: 'num' }, { l: 'Damaged', k: 'damagedQty', t: 'num' }, { l: 'Value', k: 'stockValue', t: 'money' }], rows) : emptyState('No stock records', 'box')) });
PAGES['r-warehouses'] = reportPage({ title: 'Warehouse report', subtitle: 'Warehouse-wise stock summary', url: '/api/reports/warehouses',
  build: rows => (rows.length ? table([{ l: 'Warehouse', k: 'warehouse', t: 'strong' }, { l: 'Products', k: 'products', t: 'num' }, { l: 'Physical', k: 'physicalQty', t: 'num' }, { l: 'Reserved', k: 'reservedQty', t: 'num' }, { l: 'Damaged', k: 'damagedQty', t: 'num' }, { l: 'Stock value', k: 'stockValue', t: 'money' }], rows) : emptyState('No stock records', 'warehouse')) });
const partyCols = [{ l: 'Name', k: 'name', t: 'strong' }, { l: 'Invoiced', k: 'invoiced', t: 'money' }, { l: 'Paid', k: 'paid', t: 'money' }, { l: 'Returns', k: 'returns', t: 'money' }, { l: 'Outstanding', k: 'outstanding', t: 'money' }];
PAGES['r-suppliers'] = reportPage({ title: 'Supplier report', subtitle: 'Transactions and balance per supplier', url: '/api/reports/suppliers', build: rows => (rows.length ? table(partyCols, rows) : emptyState('No suppliers', 'truck')) });
PAGES['r-customers'] = reportPage({ title: 'Customer report', subtitle: 'Transactions and balance per customer', url: '/api/reports/customers', build: rows => (rows.length ? table(partyCols, rows) : emptyState('No customers', 'users')) });
PAGES['r-outstanding'] = reportPage({ title: 'Outstanding report', subtitle: 'Payables and receivables with overdue amounts', url: '/api/reports/outstanding',
  build: d => h('div', { class: 'grid g2', style: { padding: '18px' } },
    h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Payable to suppliers · ', money(d.totalPayable)), d.suppliersPayable.length ? table([{ l: 'Supplier', k: 'name' }, { l: 'Outstanding', k: 'outstanding', t: 'money' }, { l: 'Overdue', k: 'overdueAmount', t: 'money' }], d.suppliersPayable) : emptyState('Nothing payable', 'check')),
    h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Receivable from customers · ', money(d.totalReceivable)), d.customersReceivable.length ? table([{ l: 'Customer', k: 'name' }, { l: 'Outstanding', k: 'outstanding', t: 'money' }, { l: 'Overdue', k: 'overdueAmount', t: 'money' }], d.customersReceivable) : emptyState('Nothing receivable', 'check'))) });
const rateCols = [{ l: 'GST rate', k: 'ratePercent', t: 'pct' }, { l: 'Taxable value', k: 'taxableValue', t: 'money' }, { l: 'Tax amount', k: 'taxAmount', t: 'money' }];
PAGES['r-gst'] = reportPage({ title: 'GST report', subtitle: 'Output tax vs input tax credit', url: '/api/reports/gst', dated: true,
  build: d => h('div', null, h('div', { class: 'grid g4', style: { padding: '18px' } }, kpiCard('Output tax (sales)', money(d.netOutputTax), 'up', 'orange', 'after sales returns'), kpiCard('Input tax credit', money(d.netInputTax), 'down', 'sky', 'after purchase returns'),
    kpiCard('Net GST payable', money(d.netPayable), 'percent', 'indigo'), kpiCard('CGST / SGST', `${money(d.cgstPayable)} / ${money(d.sgstPayable)}`, 'card', 'violet', 'intra-state split')),
    h('div', { class: 'grid g2', style: { padding: '0 18px 18px' } }, h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Output tax by rate'), d.outputByRate.length ? table(rateCols, d.outputByRate) : emptyState('No sales', 'file')),
      h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Input tax by rate'), d.inputByRate.length ? table(rateCols, d.inputByRate) : emptyState('No purchases', 'file')))) });
PAGES['r-profit'] = reportPage({ title: 'Profit report', subtitle: 'Net sales revenue vs cost of goods sold', url: '/api/reports/profit', dated: true,
  build: d => h('div', { class: 'grid g4', style: { padding: '18px' } }, kpiCard('Net revenue', money(d.netRevenue), 'dollar', 'indigo', `Sales ${money(d.salesRevenue)} − returns ${money(d.salesReturns)}`), kpiCard('Cost of goods sold', money(d.costOfGoodsSold), 'box', 'orange'),
    kpiCard('Gross profit', money(d.grossProfit), 'up', Number(d.grossProfit) >= 0 ? 'emerald' : 'rose'), kpiCard('Margin', d.marginPercent + '%', 'percent', 'violet')) });

/* ---------------------------------------------------------------- ADMIN */
const ROLE_CHIPS = r => h('div', { class: 'chips' }, r.roles.map(x => h('span', { class: 'chip-t' }, x.replace(/_/g, ' '))));
PAGES.users = resourcePage({
  title: 'Users & roles', subtitle: 'Admin-controlled accounts with role-based access', url: '/api/users', sort: 'id,desc', noDetail: true,
  columns: [{ l: 'Username', k: 'username', t: 'strong' }, { l: 'Name', k: 'fullName' }, { l: 'Email', k: 'email' }, { l: 'Roles', fmt: ROLE_CHIPS }, { l: 'Status', fmt: r => badge(r.active ? 'Active' : 'Inactive') }],
  creates: [{ label: 'New user', roles: 'admin', run: reload => openForm({ title: 'Create user', submit: 'Create user',
    fields: [T('username', 'Username', { required: true }), { name: 'password', label: 'Password', type: 'password', required: true, hint: 'Minimum 8 characters' }, T('fullName', 'Full name'), { name: 'email', label: 'Email', type: 'email' },
      { name: 'roles', label: 'Roles', type: 'multiselect', options: ROLE_OPTIONS, required: true }], onSubmit: submitTo('/api/users', 'User created', reload) }) }],
  actions: () => [
    { label: 'Edit', roles: 'admin', form: (r, reload) => openForm({ title: 'Edit ' + r.username, values: r, submit: 'Save',
      fields: [T('fullName', 'Full name'), { name: 'email', label: 'Email', type: 'email' }, { name: 'roles', label: 'Roles', type: 'multiselect', options: ROLE_OPTIONS }, { name: 'active', label: 'Active', type: 'checkbox' }],
      onSubmit: async v => { await api('/api/users/' + r.id, { method: 'PUT', body: v }); toast('User updated'); reload(); } }) },
    act('Reset password', r => `/api/users/${r.id}/reset-password`, { roles: 'admin', fields: [{ name: 'newPassword', label: 'New password', type: 'password', required: true }], done: 'Password reset' }),
  ],
});
PAGES.audit = resourcePage({
  title: 'Audit log', subtitle: 'Who did what, and when', url: '/api/audit-logs', noDetail: true, size: 15,
  columns: [{ l: 'When', k: 'createdAt', t: 'datetime' }, { l: 'User', k: 'createdBy', t: 'strong' }, { l: 'Action', k: 'action', t: 'badge' }, { l: 'Entity', k: 'entityType' }, { l: 'Reference', k: 'entityId' }, { l: 'Details', k: 'details' }],
});

/* ---------------------------------------------------------------- DASHBOARD */
PAGES.dashboard = {
  title: 'Dashboard', subtitle: 'Business overview',
  async render(root) {
    root.append(skeleton(8));
    const [d, low] = await Promise.all([api('/api/dashboard'), api('/api/inventory/alerts/low-stock').catch(() => [])]);
    const hour = new Date().getHours();
    const greet = hour < 12 ? 'Good morning' : hour < 17 ? 'Good afternoon' : 'Good evening';
    const quick = [];
    if (can('sales')) quick.push(h('button', { class: 'btn primary', onclick: () => soForm(() => { location.hash = '#/sales-orders'; }) }, icon('plus', 16), 'New sales order'));
    if (can('purchase')) quick.push(h('button', { class: 'btn', onclick: () => poForm(() => { location.hash = '#/purchase-orders'; }) }, icon('plus', 16), 'New purchase order'));
    const chart = h('div', { style: { padding: '8px 14px 14px' } });
    const don = h('div');
    const healthy = Math.max(0, d.totalProducts - d.lowStockProducts - d.outOfStockProducts);
    root.replaceChildren(
      pageHead(`${greet}, ${(S.user.fullName || S.user.username).split(' ')[0]} 👋`, "Here's what's happening across purchase, inventory and sales.", quick),
      h('div', { class: 'grid g4', style: { marginBottom: '18px' } },
        kpiCard('Total sales', money(d.totalSalesAmount), 'up', 'emerald', `Today ${money(d.todaysSales)}`), kpiCard('Total purchases', money(d.totalPurchaseAmount), 'cart', 'orange'),
        kpiCard('Inventory value', money(d.totalInventoryValue), 'box', 'indigo'), kpiCard('Pending orders', `${d.pendingSalesOrders} sales · ${d.pendingPurchaseOrders} purchase`, 'clipboard', 'sky')),
      h('div', { class: 'grid g-main', style: { marginBottom: '18px' } },
        h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Sales vs purchases · last 12 months'),
          h('div', { class: 'legend', style: { paddingTop: '10px' } }, h('span', null, h('i', { style: { background: '#10b981' } }), 'Sales'), h('span', null, h('i', { style: { background: '#f97316' } }), 'Purchases')), chart),
        h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Stock health'), don)),
      h('div', { class: 'grid', style: { gridTemplateColumns: 'repeat(5,1fr)', marginBottom: '18px' } },
        [['Customers', d.totalCustomers, 'users'], ['Suppliers', d.totalSuppliers, 'truck'], ['Products', d.totalProducts, 'box'], ['Low stock', d.lowStockProducts, 'alert'], ['Out of stock', d.outOfStockProducts, 'alert']]
          .map(([l, v, i]) => h('div', { class: 'card mini' }, h('div', { class: 'm-ico' }, icon(i, 20)), h('div', null, h('b', null, num(v)), h('span', { class: 'l' }, l))))),
      h('div', { class: 'grid g2' },
        h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Recent transactions'),
          d.recentTransactions.length ? h('div', { style: { marginTop: '8px' } }, d.recentTransactions.map(t => h('div', { class: 'txn' },
            h('div', { class: 't-ic ' + (t.type === 'SALE' ? 's' : 'p') }, icon(t.type === 'SALE' ? 'up' : 'down', 18)), h('div', null, h('b', null, t.party), h('small', null, `${t.docNo} · ${fdate(t.date)}`)),
            h('div', { class: 'amt' }, money(t.amount), h('div', null, badge(t.type === 'SALE' ? 'Sale' : 'Purchase')))))) : emptyState('No transactions yet', 'activity')),
        h('div', { class: 'card' }, h('div', { class: 'card-title' }, 'Needs restocking'), low.length ? table(alertCols.slice(0, 5), low.slice(0, 6)) : emptyState('Nothing running low', 'check'))));
    lineChart(chart, d.monthly.map(m => m.month.slice(2)), [{ name: 'Sales', color: '#10b981', data: d.monthly.map(m => Number(m.sales)) }, { name: 'Purchases', color: '#f97316', data: d.monthly.map(m => Number(m.purchases)) }]);
    donut(don, [{ label: 'Healthy', value: healthy, color: '#10b981' }, { label: 'Low stock', value: d.lowStockProducts, color: '#f59e0b' }, { label: 'Out of stock', value: d.outOfStockProducts, color: '#ef4444' }], d.totalProducts, 'products');
  },
};

/* ---------------------------------------------------------------- SHELL / ROUTER / AUTH */
function showLogin() {
  const root = $('#root'); root.replaceChildren();
  const u = h('input', { class: 'input', placeholder: 'Username', autocomplete: 'username', autofocus: true });
  const p = h('input', { class: 'input', type: 'password', placeholder: 'Password', autocomplete: 'current-password' });
  const err = h('div', { class: 'form-error' });
  const btn = h('button', { class: 'btn primary', type: 'submit' }, 'Sign in');
  const go = async e => {
    e.preventDefault(); err.classList.remove('show'); btn.disabled = true;
    try {
      const r = await api('/api/auth/login', { method: 'POST', body: { username: u.value.trim(), password: p.value }, noAuthRedirect: true });
      setSession(r); location.hash = '#/dashboard'; boot();
    } catch (ex) { err.textContent = ex.message; err.classList.add('show'); } finally { btn.disabled = false; }
  };
  root.append(h('div', { class: 'auth' },
    h('div', { class: 'auth-hero' },
      h('div', { class: 'brand' }, h('div', { class: 'logo' }, icon('layers', 20)), h('div', null, h('b', null, 'Nimbus ERP'), h('small', null, 'Purchase · Inventory · Sales'))),
      h('div', null, h('h1', null, 'Run your whole supply chain from one calm workspace.'), h('p', { class: 'lead' }, 'Purchase orders, live stock, sales, payments and GST reports — all connected, all in real time.'),
        h('div', { class: 'feat' }, [['truck', 'Purchase → GRN → stock updates automatically'], ['box', 'Multi-warehouse stock with reservations & batches'], ['dollar', 'Invoices, payments, outstanding & GST reports']].map(([i, t]) => h('div', null, h('span', { class: 'ic' }, icon(i, 18)), t)))),
      h('small', { style: { color: '#c4c7ff' } }, '© Nimbus ERP')),
    h('div', { class: 'auth-form' }, h('form', { class: 'auth-card', onsubmit: go },
      h('h2', null, 'Welcome back'), h('p', { class: 'muted', style: { marginTop: '6px' } }, 'Sign in to continue to your workspace'),
      h('div', { class: 'field' }, h('label', null, 'Username'), u), h('div', { class: 'field' }, h('label', null, 'Password'), p),
      h('div', { style: { marginTop: '14px' } }, err), btn,
      h('div', { class: 'hint-box' }, 'First time? Sign in with the seeded admin account (admin / Admin@123) and change the password from the profile menu.')))));
}
function logout() {
  if (S.token) api('/api/auth/logout', { method: 'POST', noAuthRedirect: true }).catch(() => {});
  setSession(null); showLogin();
}
function changePassword() {
  openForm({ title: 'Change password', submit: 'Update password',
    fields: [{ name: 'currentPassword', label: 'Current password', type: 'password', required: true, full: true }, { name: 'newPassword', label: 'New password', type: 'password', required: true, full: true, hint: 'Minimum 8 characters' }],
    onSubmit: async v => { await api('/api/auth/change-password', { method: 'POST', body: v }); toast('Password updated'); } });
}
function initials(n) { return (n || '?').split(/\s+/).map(x => x[0]).slice(0, 2).join('').toUpperCase(); }

function buildShell() {
  const root = $('#root'); root.replaceChildren();
  const name = S.user.fullName || S.user.username;
  const nav = h('nav', { class: 'sidebar', id: 'sidebar' },
    h('div', { class: 'brand' }, h('div', { class: 'logo' }, icon('layers', 20)), h('div', null, h('b', null, 'Nimbus ERP'), h('small', null, 'Enterprise suite'))),
    NAV.filter(g => can(g.roles)).map(g => [h('div', { class: 'nav-group' }, g.group),
      g.items.map(i => h('a', { class: 'nav-item', href: '#/' + i.id, 'data-id': i.id, onclick: () => $('#sidebar').classList.remove('open') }, icon(i.icon, 18), i.label))]),
    h('div', { class: 'side-user' }, h('div', { class: 'avatar' }, initials(name)), h('div', null, h('b', null, name), h('small', null, S.user.roles[0].replace(/_/g, ' ')))));
  const bell = h('div', { style: { position: 'relative' } });
  const me = h('div', { style: { position: 'relative' } });
  const theme = h('button', { class: 'icon-btn', title: 'Toggle theme', onclick: () => {
    const t = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    document.documentElement.dataset.theme = t; localStorage.setItem('erp_theme', t);
  } }, icon('moon'));
  const top = h('header', { class: 'topbar' },
    h('button', { class: 'icon-btn', id: 'menuBtn', onclick: () => $('#sidebar').classList.toggle('open') }, icon('menu')),
    h('div', null, h('div', { class: 'crumb', id: 'crumb' }), h('h2', { id: 'ttl' }, 'Dashboard')), h('div', { class: 'spacer' }), theme, bell, me);
  root.append(h('div', { class: 'app' }, nav, h('div', { class: 'main' }, top, h('main', { class: 'content', id: 'view' }))));

  // notifications
  let dd = null;
  const closeDd = () => { if (dd) { dd.remove(); dd = null; } };
  document.addEventListener('click', e => { if (dd && !e.target.closest('.dropdown') && !e.target.closest('.icon-btn')) closeDd(); });
  const bellBtn = h('button', { class: 'icon-btn', title: 'Notifications' }, icon('bell'));
  bell.append(bellBtn);
  async function refreshBell() {
    try {
      const p = await api('/api/notifications?size=8');
      bellBtn.querySelector('.dot') && bellBtn.querySelector('.dot').remove();
      if (p.totalElements > 0) bellBtn.append(h('span', { class: 'dot' }, p.totalElements > 9 ? '9+' : p.totalElements));
      bellBtn.onclick = () => {
        if (dd) { closeDd(); return; }
        dd = h('div', { class: 'dropdown' }, h('div', { class: 'dd-head' }, 'Notifications'),
          p.content.length ? p.content.map(n => h('div', { class: 'dd-item' }, icon('alert', 16), h('div', { style: { flex: 1 } }, n.message, h('div', { class: 'muted', style: { fontSize: '11.5px' } }, fdt(n.createdAt))),
            h('button', { class: 'btn sm', onclick: async () => { await api(`/api/notifications/${n.id}/seen`, { method: 'POST' }); closeDd(); refreshBell(); } }, 'Dismiss')))
            : h('div', { class: 'empty', style: { padding: '28px' } }, 'You are all caught up 🎉'));
        bell.append(dd);
      };
    } catch (e) { /* ignore */ }
  }
  refreshBell(); setInterval(refreshBell, 60000);

  // profile menu
  const meBtn = h('button', { class: 'icon-btn', style: { width: 'auto', padding: '0 6px 0 4px', gap: '8px', display: 'inline-flex', alignItems: 'center' } }, h('div', { class: 'avatar', style: { width: '28px', height: '28px', borderRadius: '9px', fontSize: '12px' } }, initials(name)), h('span', { style: { fontWeight: 600, color: 'var(--text)' } }, name.split(' ')[0]));
  me.append(meBtn);
  let md = null;
  meBtn.onclick = () => {
    if (md) { md.remove(); md = null; return; }
    md = h('div', { class: 'dropdown dd-menu' }, h('button', { onclick: () => { md.remove(); md = null; changePassword(); } }, icon('lock', 16), 'Change password'), h('button', { onclick: logout }, icon('out', 16), 'Sign out'));
    me.append(md);
  };
  document.addEventListener('click', e => { if (md && !e.target.closest('.dd-menu') && !e.target.closest('.icon-btn')) { md.remove(); md = null; } });
}

let routeSeq = 0;
async function route() {
  const view = $('#view'); if (!view) return;
  const id = location.hash.replace(/^#\/?/, '') || 'dashboard';
  const page = PAGES[id] || PAGES.dashboard;
  const curId = PAGES[id] ? id : 'dashboard';
  document.querySelectorAll('.nav-item').forEach(a => a.classList.toggle('active', a.dataset.id === curId));
  const t = TITLES[curId] || { label: 'Dashboard', group: 'Overview' };
  $('#ttl').textContent = t.label; $('#crumb').textContent = t.group;
  const mine = ++routeSeq;
  const holder = h('div'); view.replaceChildren(holder);
  try { await page.render(holder); }
  catch (e) {
    if (mine !== routeSeq) return;
    holder.replaceChildren(h('div', { class: 'card empty' }, h('div', { class: 'e-ic' }, icon('alert', 28)), h('b', null, 'Something went wrong'), h('p', null, e.message),
      h('button', { class: 'btn primary', style: { marginTop: '14px' }, onclick: route }, 'Try again')));
  }
  window.scrollTo(0, 0);
}
function boot() {
  if (!S.token || !S.user) { showLogin(); return; }
  buildShell(); route();
}
window.addEventListener('hashchange', route);
boot();
