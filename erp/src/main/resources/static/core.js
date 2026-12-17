'use strict';
/* =====================================================================
   Nimbus ERP - UI core: helpers, api client, modal, forms, tables, charts
   ===================================================================== */
const $ = (s, el = document) => el.querySelector(s);

function h(tag, attrs, ...kids) {
  const el = document.createElement(tag);
  if (attrs) for (const [k, v] of Object.entries(attrs)) {
    if (v == null || v === false) continue;
    if (k === 'class') el.className = v;
    else if (k === 'html') el.innerHTML = v;
    else if (k === 'style' && typeof v === 'object') Object.assign(el.style, v);
    else if (k.startsWith('on') && typeof v === 'function') el.addEventListener(k.slice(2), v);
    else if (v === true) el.setAttribute(k, '');
    else el.setAttribute(k, v);
  }
  for (const c of kids.flat(Infinity)) {
    if (c == null || c === false) continue;
    el.append(c.nodeType ? c : document.createTextNode(String(c)));
  }
  return el;
}
const get = (o, path) => path.split('.').reduce((a, k) => (a == null ? a : a[k]), o);
const S = {
  token: localStorage.getItem('erp_token'),
  user: JSON.parse(localStorage.getItem('erp_user') || 'null'),
};

/* ---------- icons (feather style) ---------- */
const ICONS = {
  grid: 'M3 3h7v7H3z|M14 3h7v7h-7z|M14 14h7v7h-7z|M3 14h7v7H3z',
  box: 'M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z|M3.27 6.96L12 12.01l8.73-5.05|M12 22.08V12',
  tag: 'M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z|M7 7h.01',
  layers: 'M12 2L2 7l10 5 10-5-10-5z|M2 17l10 5 10-5|M2 12l10 5 10-5',
  users: 'M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2|M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z|M23 21v-2a4 4 0 0 0-3-3.87|M16 3.13a4 4 0 0 1 0 7.75',
  user: 'M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2|M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z',
  truck: 'M1 3h15v13H1z|M16 8h4l3 3v5h-7V8z|M5.5 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z|M18.5 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z',
  cart: 'M9 22a1 1 0 1 0 0-2 1 1 0 0 0 0 2z|M20 22a1 1 0 1 0 0-2 1 1 0 0 0 0 2z|M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6',
  file: 'M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z|M14 2v6h6|M16 13H8|M16 17H8|M10 9H8',
  card: 'M1 4h22v16H1z|M1 10h22',
  bars: 'M18 20V10|M12 20V4|M6 20v-6',
  sliders: 'M4 21v-7|M4 10V3|M12 21v-9|M12 8V3|M20 21v-5|M20 12V3|M1 14h6|M9 8h6|M17 16h6',
  bell: 'M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9|M13.73 21a2 2 0 0 1-3.46 0',
  out: 'M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4|M16 17l5-5-5-5|M21 12H9',
  moon: 'M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z',
  plus: 'M12 5v14|M5 12h14',
  search: 'M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z|M21 21l-4.35-4.35',
  alert: 'M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z|M12 9v4|M12 17h.01',
  repeat: 'M17 1l4 4-4 4|M3 11V9a4 4 0 0 1 4-4h14|M7 23l-4-4 4-4|M21 13v2a4 4 0 0 1-4 4H3',
  dollar: 'M12 1v22|M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6',
  activity: 'M22 12h-4l-3 9L9 3l-3 9H2',
  shield: 'M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z',
  x: 'M18 6L6 18|M6 6l12 12',
  edit: 'M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7|M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z',
  check: 'M20 6L9 17l-5-5',
  warehouse: 'M21 8v13H3V8|M1 3h22v5H1z|M10 12h4',
  clipboard: 'M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2|M9 2h6v4H9z',
  percent: 'M19 5L5 19|M6.5 9a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z|M17.5 20a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z',
  menu: 'M3 12h18|M3 6h18|M3 18h18',
  up: 'M23 6l-9.5 9.5-5-5L1 18|M17 6h6v6',
  down: 'M23 18l-9.5-9.5-5 5L1 6|M17 18h6v-6',
  lock: 'M19 11H5a2 2 0 0 0-2 2v7a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7a2 2 0 0 0-2-2z|M7 11V7a5 5 0 0 1 10 0v4',
  list: 'M8 6h13|M8 12h13|M8 18h13|M3 6h.01|M3 12h.01|M3 18h.01',
  book: 'M4 19.5A2.5 2.5 0 0 1 6.5 17H20|M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z',
  inbox: 'M22 12h-6l-2 3h-4l-2-3H2|M5.45 5.11L2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.45-6.89A2 2 0 0 0 16.76 4H7.24a2 2 0 0 0-1.79 1.11z',
  printer: 'M6 9V2h12v7|M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2|M6 14h12v8H6z',
  eye: 'M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z|M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z',
};
function icon(name, size = 18) {
  const paths = (ICONS[name] || ICONS.box).split('|').map(d => `<path d="${d}"/>`).join('');
  const s = document.createElement('span');
  s.className = 'ic';
  s.innerHTML = `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${paths}</svg>`;
  return s;
}

/* ---------- formatting ---------- */
const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 });
const money = v => (v == null || v === '' ? '—' : inr.format(Number(v)));
const num = v => (v == null ? '—' : new Intl.NumberFormat('en-IN').format(v));
const parseD = v => new Date(typeof v === 'string' && v.length === 10 ? v + 'T00:00:00' : v);
const fdate = v => (v ? parseD(v).toLocaleDateString('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }) : '—');
const fdt = v => (v ? parseD(v).toLocaleString('en-IN', { day: '2-digit', month: 'short', hour: '2-digit', minute: '2-digit' }) : '—');
const compact = v => (v >= 1e7 ? (v / 1e7).toFixed(1) + 'Cr' : v >= 1e5 ? (v / 1e5).toFixed(1) + 'L' : v >= 1e3 ? (v / 1e3).toFixed(0) + 'K' : String(Math.round(v)));
const human = k => k.replace(/([A-Z])/g, ' $1').replace(/_/g, ' ').replace(/^./, c => c.toUpperCase()).trim();
const today = () => new Date().toISOString().slice(0, 10);
const monthStart = () => today().slice(0, 8) + '01';

const BADGE = {
  green: 'APPROVED PAID RECEIVED DELIVERED ACCEPTED SELECTED ACTIVE YES PURCHASE_RECEIPT SALES_RETURN STOCK_TRANSFER_IN POSTED OK',
  amber: 'PENDING_APPROVAL SUBMITTED SENT OPEN ADVANCE LOW',
  red: 'REJECTED CANCELLED NO PURCHASE_DAMAGED INACTIVE OUT',
  blue: 'PARTIALLY_RECEIVED PARTIALLY_DELIVERED PARTIALLY_PAID RESERVATION RESERVATION_RELEASE PHYSICAL_COUNT MANUAL',
  purple: 'CONVERTED CLOSED STOCK_ADJUSTMENT',
  orange: 'UNPAID SALES_DELIVERY PURCHASE_RETURN STOCK_TRANSFER_OUT',
};
function badge(text) {
  const t = String(text ?? '—');
  const cls = Object.keys(BADGE).find(k => BADGE[k].split(' ').includes(t.toUpperCase())) || '';
  return h('span', { class: 'badge ' + cls }, t.replace(/_/g, ' '));
}

/* ---------- auth / api ---------- */
const GROUPS = (() => {
  const A = ['SUPER_ADMIN', 'ADMIN'];
  const purchase = [...A, 'PURCHASE_MANAGER', 'PURCHASE_STAFF'];
  const sales = [...A, 'SALES_MANAGER', 'SALES_STAFF'];
  return {
    admin: A, purchase, purchaseApprove: [...A, 'PURCHASE_MANAGER'], receiving: [...purchase, 'INVENTORY_MANAGER'],
    purchaseBilling: [...purchase, 'ACCOUNTANT'], inventory: [...A, 'INVENTORY_MANAGER'],
    sales, salesApprove: [...A, 'SALES_MANAGER'], delivering: [...sales, 'INVENTORY_MANAGER'],
    salesBilling: [...sales, 'ACCOUNTANT'], finance: [...A, 'ACCOUNTANT'],
  };
})();
function can(group) {
  if (!group) return true;
  const list = Array.isArray(group) ? group : GROUPS[group] || [];
  return !!S.user && S.user.roles.some(r => list.includes(r));
}
function setSession(r) {
  if (!r) { S.token = null; S.user = null; localStorage.removeItem('erp_token'); localStorage.removeItem('erp_user'); return; }
  S.token = r.token;
  S.user = { username: r.username, fullName: r.fullName, roles: r.roles };
  localStorage.setItem('erp_token', S.token);
  localStorage.setItem('erp_user', JSON.stringify(S.user));
}
async function api(path, opts = {}) {
  const headers = {};
  if (opts.body !== undefined) headers['Content-Type'] = 'application/json';
  if (S.token) headers.Authorization = 'Bearer ' + S.token;
  const res = await fetch(path, { method: opts.method || 'GET', headers, body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined });
  if (res.status === 401 && !opts.noAuthRedirect) { if (typeof logout === 'function') logout(); throw new Error('Session expired. Please login again.'); }
  const text = await res.text();
  let data = null;
  if (text) { try { data = JSON.parse(text); } catch (e) { data = text; } }
  if (!res.ok) {
    const err = new Error((data && data.message) || res.statusText || 'Request failed');
    err.fields = data && data.fieldErrors; err.status = res.status;
    throw err;
  }
  return data;
}

/* ---------- toast / modal ---------- */
function toast(msg, type = 'ok') {
  let c = $('#toasts');
  if (!c) { c = h('div', { id: 'toasts' }); document.body.append(c); }
  const t = h('div', { class: 'toast ' + type }, icon(type === 'ok' ? 'check' : 'alert', 18), h('span', null, msg));
  c.append(t);
  setTimeout(() => { t.classList.add('out'); setTimeout(() => t.remove(), 300); }, 4200);
}
function openModal({ title, subtitle, body, footer, wide, className, onClose }) {
  const back = h('div', { class: 'modal-back' });
  const esc = e => { if (e.key === 'Escape') close(); };
  let closed = false;
  function close() {
    if (closed) return; closed = true;
    back.classList.remove('show'); document.removeEventListener('keydown', esc);
    setTimeout(() => back.remove(), 180);
    if (onClose) onClose();
  }
  const box = h('div', { class: 'modal' + (wide ? ' wide' : '') + (className ? ' ' + className : '') },
    h('div', { class: 'modal-head' },
      h('div', null, h('h3', null, title), subtitle ? h('p', { class: 'muted' }, subtitle) : null),
      h('button', { class: 'icon-btn', type: 'button', onclick: close, 'aria-label': 'Close' }, icon('x'))),
    h('div', { class: 'modal-body' }, body),
    footer ? h('div', { class: 'modal-foot' }, footer) : null);
  back.append(box);
  document.body.append(back);
  requestAnimationFrame(() => back.classList.add('show'));
  document.addEventListener('keydown', esc);
  back.addEventListener('mousedown', e => { if (e.target === back) close(); });
  return { close, el: box };
}
function confirmDialog(message, { title = 'Please confirm', okLabel = 'Confirm', danger = false } = {}) {
  return new Promise(resolve => {
    let m, answered = false;
    const done = v => { answered = true; m.close(); resolve(v); };
    const ok = h('button', { class: 'btn ' + (danger ? 'danger' : 'primary'), onclick: () => done(true) }, okLabel);
    const cancel = h('button', { class: 'btn ghost', onclick: () => done(false) }, 'Cancel');
    m = openModal({ title, body: h('p', null, message), footer: [cancel, ok], onClose: () => { if (!answered) resolve(false); } });
  });
}

/* ---------- lookups (dropdown sources) ---------- */
const asList = d => (Array.isArray(d) ? d : (d && d.content) || []);
const mk = (url, map, filter = () => true) => () => api(url).then(d => asList(d).filter(filter).map(map));
const nm = (code, name) => `${code} · ${name}`;
const LK = {
  products: mk('/api/master/products?size=2000&sort=name', p => ({ v: p.id, l: nm(p.code, p.name), meta: p }), p => p.active),
  suppliers: mk('/api/master/suppliers?size=1000&sort=name', s => ({ v: s.id, l: nm(s.code, s.name), meta: s }), s => s.active),
  customers: mk('/api/master/customers?size=1000&sort=name', c => ({ v: c.id, l: nm(c.code, c.name), meta: c }), c => c.active),
  warehouses: mk('/api/master/warehouses?size=500&sort=name', w => ({ v: w.id, l: nm(w.code, w.name), meta: w }), w => w.active),
  categories: mk('/api/master/categories?size=500&sort=name', c => ({ v: c.id, l: nm(c.code, c.name) }), c => c.active),
  brands: mk('/api/master/brands?size=500&sort=name', b => ({ v: b.id, l: b.name }), b => b.active),
  units: mk('/api/master/units?size=200&sort=name', u => ({ v: u.id, l: nm(u.code, u.name) }), u => u.active),
  approvedRequisitions: mk('/api/purchase/requisitions?status=APPROVED&size=200&sort=id,desc', r => ({ v: r.id, l: r.docNo, meta: r })),
  receivablePOs: mk('/api/purchase/orders?size=200&sort=id,desc', o => ({ v: o.id, l: `${o.docNo} · ${o.supplierName}`, meta: o }), o => ['APPROVED', 'PARTIALLY_RECEIVED'].includes(o.status)),
  deliverableSOs: mk('/api/sales/orders?size=200&sort=id,desc', o => ({ v: o.id, l: `${o.docNo} · ${o.customerName}`, meta: o }), o => ['APPROVED', 'PARTIALLY_DELIVERED'].includes(o.status)),
};
const LKcache = {};
function lookup(name) {
  const c = LKcache[name];
  if (c && Date.now() - c.t < 60000) return c.p;
  const p = LK[name]();
  LKcache[name] = { t: Date.now(), p };
  p.catch(() => delete LKcache[name]);
  return p;
}
const clearLookups = () => { for (const k of Object.keys(LKcache)) delete LKcache[k]; };
const ROLE_OPTIONS = ['SUPER_ADMIN', 'ADMIN', 'PURCHASE_MANAGER', 'PURCHASE_STAFF', 'INVENTORY_MANAGER', 'SALES_MANAGER', 'SALES_STAFF', 'ACCOUNTANT', 'VIEWER'].map(r => ({ v: r, l: r.replace(/_/g, ' ') }));
const METHOD_OPTIONS = ['CASH', 'UPI', 'BANK_TRANSFER', 'CHEQUE', 'CARD'].map(r => ({ v: r, l: r.replace(/_/g, ' ') }));

/* ---------- form controls ---------- */
function makeControl(def, value, form) {
  const t = def.type || 'text';
  const listeners = [];
  const emit = (...a) => listeners.forEach(f => f(...a));
  const c = { on: f => listeners.push(f), emit };

  if (t === 'select') {
    const sel = h('select', { class: 'input' });
    let map = new Map(), pending = value;
    c.setOptions = opts => {
      const cur = sel.value;
      sel.innerHTML = '';
      sel.append(h('option', { value: '' }, def.placeholder || 'Select…'));
      map = new Map();
      (opts || []).forEach(o => { map.set(String(o.v), o); sel.append(h('option', { value: String(o.v) }, o.l)); });
      let applied = false;
      if (pending != null && map.has(String(pending))) { sel.value = String(pending); pending = null; applied = true; }
      else sel.value = map.has(cur) ? cur : '';
      if (applied) emit(c.get(), c.meta(), false);
    };
    c.get = () => (sel.value === '' || !map.has(sel.value) ? null : map.get(sel.value).v);
    c.meta = () => (map.has(sel.value) ? map.get(sel.value).meta : null);
    c.set = v => { if (map.size) sel.value = v == null ? '' : String(v); else pending = v; };
    c.el = sel;
    const src = def.options || (def.optionsFrom && (() => lookup(def.optionsFrom)));
    if (Array.isArray(src)) { c.setOptions(src); c.loaded = Promise.resolve(); }
    else if (typeof src === 'function') {
      c.setOptions([]);
      c.loaded = Promise.resolve(src()).then(o => c.setOptions(o)).catch(() => {});
    } else { c.setOptions([]); c.loaded = Promise.resolve(); }
    sel.addEventListener('change', () => emit(c.get(), c.meta(), true));
    return c;
  }
  if (t === 'multiselect') {
    const box = h('div', { class: 'multi' });
    let opts = [], pending = value || [];
    const checked = () => [...box.querySelectorAll('input:checked')].map(i => opts[Number(i.dataset.i)].v);
    c.setOptions = o => {
      const cur = box.children.length ? checked() : pending;
      opts = o || []; box.innerHTML = '';
      opts.forEach((op, i) => {
        const cb = h('input', { type: 'checkbox', 'data-i': i });
        cb.checked = cur.includes(op.v);
        cb.addEventListener('change', () => emit(c.get()));
        box.append(h('label', { class: 'opt' }, cb, op.l));
      });
    };
    c.get = checked;
    c.set = v => { pending = v || []; c.setOptions(opts); };
    c.el = box;
    const src = def.options || (def.optionsFrom && (() => lookup(def.optionsFrom)));
    if (Array.isArray(src)) { c.setOptions(src); c.loaded = Promise.resolve(); }
    else if (typeof src === 'function') { c.loaded = Promise.resolve(src()).then(o => c.setOptions(o)).catch(() => {}); }
    return c;
  }
  if (t === 'checkbox') {
    const cb = h('input', { type: 'checkbox' });
    cb.checked = value == null ? !!def.default : !!value;
    c.el = h('label', { class: 'switch' }, cb, h('span', { class: 'slider' }));
    c.get = () => cb.checked; c.set = v => { cb.checked = !!v; };
    cb.addEventListener('change', () => emit(cb.checked));
    return c;
  }
  if (t === 'static') {
    let val = value;
    const el = h('div', { class: 'static' }, def.fmt ? def.fmt(val) : val ?? '—');
    c.el = el; c.get = () => val;
    c.set = v => { val = v; el.textContent = def.fmt ? def.fmt(v) : v ?? '—'; };
    return c;
  }
  if (t === 'hidden') {
    let val = value;
    c.el = document.createComment('hidden'); c.get = () => val; c.set = v => { val = v; };
    return c;
  }
  // text-like inputs
  const isArea = t === 'textarea';
  const el = isArea ? h('textarea', { class: 'input' })
    : h('input', { class: 'input', type: t, placeholder: def.placeholder, step: t === 'number' ? (def.step || 'any') : null, min: def.min, autocomplete: t === 'password' ? 'new-password' : 'off' });
  if (value != null) el.value = value;
  c.el = el;
  c.get = () => {
    if (t === 'number') return el.value === '' ? null : Number(el.value);
    if (t === 'password') return el.value || null;
    return el.value.trim() === '' ? null : el.value.trim();
  };
  c.set = v => { el.value = v == null ? '' : v; };
  el.addEventListener('input', () => emit(c.get()));
  return c;
}

function makeLines(def, initial, form) {
  const cols = def.cols;
  const vis = cols.filter(c => c.type !== 'hidden');
  const tpl = vis.map(c => c.w || '1fr').join(' ') + (def.fixed ? '' : ' 38px');
  const body = h('div');
  const totalEl = h('div', { class: 'lines-total' });
  const rows = [];
  const c = { on() {} };

  function recompute() {
    if (!def.totals) return;
    let t = 0;
    rows.forEach(e => {
      const q = e.rc.quantity ? e.rc.quantity.get() : 0, p = e.rc.unitPrice ? e.rc.unitPrice.get() : 0;
      const d = e.rc.discountPercent ? e.rc.discountPercent.get() : 0, x = e.rc.taxPercent ? e.rc.taxPercent.get() : 0;
      t += (q || 0) * (p || 0) * (1 - (d || 0) / 100) * (1 + (x || 0) / 100);
    });
    totalEl.replaceChildren(h('small', null, 'Estimated total (final amount is calculated by the server)  '), money(t));
  }
  function addRow(vals = {}) {
    const rc = {};
    const cells = [];
    cols.forEach(col => {
      const ctl = makeControl({ ...col }, vals[col.name], form);
      rc[col.name] = ctl;
      if (col.type !== 'hidden') cells.push(h('div', null, ctl.el));
      ctl.on(() => recompute());
    });
    cols.forEach(col => {
      if (col.type === 'select') rc[col.name].on((v, meta, user) => {
        if (meta) cols.forEach(cc => { if (cc.autoFrom && meta[cc.autoFrom] != null && rc[cc.name] && (user || rc[cc.name].get() == null)) { rc[cc.name].set(meta[cc.autoFrom]); } });
        recompute();
      });
    });
    const entry = { rc };
    const row = h('div', { class: 'lines-row', style: { gridTemplateColumns: tpl } }, cells,
      def.fixed ? null : h('button', { type: 'button', class: 'icon-btn danger', style: { width: '34px', height: '34px' }, onclick: () => { rows.splice(rows.indexOf(entry), 1); row.remove(); recompute(); } }, icon('x', 15)));
    entry.row = row;
    rows.push(entry); body.append(row); recompute();
    return entry;
  }
  c.setRows = arr => { rows.length = 0; body.replaceChildren(); (arr || []).forEach(addRow); recompute(); };
  c.get = () => rows.map(e => {
    const o = {};
    cols.forEach(col => { if (col.type === 'static' && !col.send) return; o[col.name] = e.rc[col.name].get(); });
    return o;
  });
  c.validate = () => {
    if (def.required && rows.length === 0) return 'Add at least one line item';
    for (let i = 0; i < rows.length; i++) {
      for (const col of cols) {
        if (col.required && (e => e == null || e === '')(rows[i].rc[col.name].get())) return `Line ${i + 1}: ${col.label || col.name} is required`;
      }
    }
    return null;
  };
  const head = h('div', { class: 'lines-row lines-head', style: { gridTemplateColumns: tpl } }, vis.map(x => h('span', null, x.label || x.name)), def.fixed ? null : h('span'));
  const foot = h('div', { class: 'lines-foot' },
    def.fixed ? h('span') : h('button', { type: 'button', class: 'btn sm', onclick: () => addRow({ ...(def.defaults || {}) }) }, icon('plus', 14), 'Add line'),
    totalEl);
  c.el = h('div', { class: 'lines' }, head, body, foot);
  const init = initial || def.initial || [];
  init.forEach(addRow);
  if (!init.length && !def.fixed && def.startWith !== 0) addRow({ ...(def.defaults || {}) });
  return c;
}

function buildForm(fields, values = {}) {
  const root = h('div', { class: 'form-grid' });
  const ctl = {}, wraps = {};
  const form = {
    el: root, ctl,
    values() { const o = {}; fields.forEach(f => { if (!f.skip) o[f.name] = ctl[f.name].get(); }); return o; },
    set(n, v) { ctl[n].set(v); },
    setOptions(n, o) { ctl[n].setOptions(o); },
    setLines(n, rows) { ctl[n].setRows(rows); },
    validate() {
      let first = null;
      fields.forEach(f => {
        const w = wraps[f.name]; if (!w) return;
        const v = ctl[f.name].get();
        let msg = null;
        if (f.type === 'lines') msg = ctl[f.name].validate();
        else if (f.required && (v == null || v === '' || (Array.isArray(v) && !v.length))) msg = 'This field is required';
        w.classList.toggle('invalid', !!msg);
        w.querySelector('.err').textContent = msg || '';
        if (msg && !first) first = msg;
      });
      return first;
    },
    markErrors(map) {
      Object.entries(map || {}).forEach(([k, msg]) => {
        const name = k.split('[')[0].split('.')[0];
        const w = wraps[name];
        if (w) { w.classList.add('invalid'); w.querySelector('.err').textContent = msg; }
      });
    },
  };
  fields.forEach(f => {
    const c = f.type === 'lines' ? makeLines(f, values[f.name], form) : makeControl(f, values[f.name], form);
    ctl[f.name] = c;
    if (f.type === 'hidden') return;
    const full = f.full || ['lines', 'textarea', 'multiselect'].includes(f.type);
    const w = h('div', { class: 'field' + (full ? ' full' : '') },
      h('label', null, f.label || human(f.name), f.required ? h('em', null, ' *') : null),
      c.el, f.hint ? h('small', { class: 'hint' }, f.hint) : null, h('small', { class: 'err' }));
    wraps[f.name] = w; root.append(w);
    if (f.onChange && c.on) c.on((v, m, user) => { if (user !== false) f.onChange(v, m, form); });
    if (f.onChange && c.loaded) c.loaded.then(() => { const v = c.get(); if (v != null) f.onChange(v, c.meta && c.meta(), form); });
  });
  return form;
}

/** Opens a modal with a generated form. onSubmit(values) must return a promise. */
function openForm({ title, subtitle, fields, values = {}, submit = 'Save', wide, onSubmit }) {
  const form = buildForm(fields, values);
  const err = h('div', { class: 'form-error' });
  const btn = h('button', { class: 'btn primary', type: 'button' }, submit);
  const cancel = h('button', { class: 'btn ghost', type: 'button' }, 'Cancel');
  const m = openModal({ title, subtitle, wide: wide || fields.some(f => f.type === 'lines'), body: [err, form.el], footer: [cancel, btn] });
  cancel.onclick = m.close;
  const run = async () => {
    err.classList.remove('show');
    const problem = form.validate();
    if (problem) { err.textContent = problem; err.classList.add('show'); return; }
    btn.disabled = true;
    try { await onSubmit(form.values(), form); m.close(); }
    catch (e) {
      err.textContent = e.message + (e.fields ? ' — ' + Object.entries(e.fields).map(([k, v]) => `${k}: ${v}`).join('; ') : '');
      err.classList.add('show'); form.markErrors(e.fields);
    } finally { btn.disabled = false; }
  };
  btn.onclick = run;
  return { modal: m, form };
}

/* ---------- tables ---------- */
function cellValue(col, row) {
  const v = col.fmt ? col.fmt(row) : get(row, col.k);
  if (v != null && typeof v === 'object' && v.nodeType) return v;
  switch (col.t) {
    case 'money': return money(v);
    case 'num': return num(v);
    case 'date': return fdate(v);
    case 'datetime': return fdt(v);
    case 'badge': return badge(v);
    case 'bool': return badge(v ? 'Yes' : 'No');
    case 'pct': return v == null ? '—' : v + '%';
    case 'delta': { const n = Number(v) || 0; return h('span', { class: n > 0 ? 'pos' : n < 0 ? 'neg' : 'muted' }, (n > 0 ? '+' : '') + n); }
    case 'strong': return h('span', { class: 'strong' }, v ?? '—');
    default: return v == null || v === '' ? '—' : v;
  }
}
const RIGHT = ['money', 'num', 'pct', 'delta'];
function table(cols, rows, { onRow, actions } = {}) {
  const head = h('tr', null, cols.map(c => h('th', { class: RIGHT.includes(c.t) ? 'r' : '' }, c.l)), actions ? h('th', { class: 'r' }, '') : null);
  const body = rows.map(r => {
    const tr = h('tr', { class: onRow ? 'click' : '' }, cols.map(c => h('td', { class: RIGHT.includes(c.t) ? 'r mono' : '' }, cellValue(c, r))));
    if (onRow) tr.addEventListener('click', e => { if (!e.target.closest('button')) onRow(r); });
    if (actions) {
      const btns = actions(r);
      tr.append(h('td', { class: 'r' }, h('div', { class: 'row-actions' }, btns)));
    }
    return tr;
  });
  return h('div', { class: 'tbl-wrap' }, h('table', null, h('thead', null, head), h('tbody', null, body)));
}
function emptyState(text = 'Nothing here yet', ic = 'inbox') {
  return h('div', { class: 'empty' }, h('div', { class: 'e-ic' }, icon(ic, 28)), h('b', null, text), h('p', null, 'Records will appear here once they are created.'));
}
function skeleton(n = 6) {
  return h('div', { style: { padding: '20px', display: 'grid', gap: '16px' } }, Array.from({ length: n }, () => h('div', { class: 'skel' })));
}

/* ---------- detail modal ---------- */
function fmtAny(k, v) {
  if (v == null || v === '') return '—';
  if (typeof v === 'boolean') return badge(v ? 'Yes' : 'No');
  if (/status|type$/i.test(k) && typeof v === 'string' && /^[A-Z_]+$/.test(v)) return badge(v);
  if (typeof v === 'number' && /(amount|total|price|cost|value|balance|paid|subtotal|discount|tax|limit|opening|invoiced|returns|outstanding)/i.test(k) && !/percent|qty|quantity/i.test(k)) return money(v);
  if (typeof v === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(v)) return fdt(v);
  if (typeof v === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(v)) return fdate(v);
  return String(v);
}
function showDetail(title, data) {
  const scalars = [], blocks = [];
  Object.entries(data).forEach(([k, v]) => {
    if (/^(id|version|createdBy|updatedBy|updatedAt)$/.test(k) || /Id$/.test(k)) return;
    if (Array.isArray(v) && v.length && typeof v[0] === 'object') {
      const keys = Object.keys(v[0]).filter(x => x !== 'id' && !/Id$/.test(x));
      blocks.push(h('div', null, h('div', { class: 'sec-title' }, human(k)),
        table(keys.map(x => ({ l: human(x), fmt: r => { const n = fmtAny(x, r[x]); return typeof n === 'string' ? n : n; } })), v)));
    } else if (v && typeof v === 'object' && !Array.isArray(v)) {
      scalars.push([k, v.name || v.code || JSON.stringify(v)]);
    } else if (!Array.isArray(v)) scalars.push([k, v]);
  });
  const grid = h('dl', { class: 'detail-grid' }, scalars.map(([k, v]) => h('div', null, h('dt', null, human(k)), h('dd', null, fmtAny(k, v)))));
  const printBtn = h('button', { class: 'btn', onclick: () => window.print() }, icon('printer', 16), 'Print');
  openModal({ title, wide: true, className: 'print-area', body: [grid, ...blocks], footer: [printBtn] });
}

/* ---------- charts ---------- */
let chartSeq = 0;
function lineChart(el, labels, series) {
  const id = ++chartSeq, W = 760, H = 270, pl = 54, pr = 16, pt = 16, pb = 32;
  const max = Math.max(1, ...series.flatMap(s => s.data)) * 1.12;
  const x = i => pl + (labels.length < 2 ? 0 : i * (W - pl - pr) / (labels.length - 1));
  const y = v => pt + (H - pt - pb) * (1 - v / max);
  const smooth = pts => pts.map((p, i) => { if (!i) return `M${p[0]},${p[1]}`; const q = pts[i - 1], cx = (q[0] + p[0]) / 2; return `C${cx},${q[1]} ${cx},${p[1]} ${p[0]},${p[1]}`; }).join(' ');
  let svg = `<svg viewBox="0 0 ${W} ${H}"><defs>${series.map((s, i) => `<linearGradient id="g${id}_${i}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${s.color}" stop-opacity=".28"/><stop offset="1" stop-color="${s.color}" stop-opacity="0"/></linearGradient>`).join('')}</defs>`;
  for (let i = 0; i <= 4; i++) {
    const v = max * i / 4, yy = y(v);
    svg += `<line x1="${pl}" x2="${W - pr}" y1="${yy}" y2="${yy}" stroke="var(--border)" stroke-dasharray="4 5"/><text x="${pl - 10}" y="${yy + 4}" text-anchor="end" font-size="11" fill="var(--muted)">${compact(v)}</text>`;
  }
  labels.forEach((l, i) => { svg += `<text x="${x(i)}" y="${H - 9}" text-anchor="middle" font-size="11" fill="var(--muted)">${l}</text>`; });
  series.forEach((s, i) => {
    const pts = s.data.map((v, k) => [x(k), y(v)]);
    const line = smooth(pts);
    svg += `<path d="${line} L${pts[pts.length - 1][0]},${y(0)} L${pts[0][0]},${y(0)} Z" fill="url(#g${id}_${i})"/><path d="${line}" fill="none" stroke="${s.color}" stroke-width="2.6" stroke-linecap="round"/>`;
    pts.forEach(p => { svg += `<circle cx="${p[0]}" cy="${p[1]}" r="3.4" fill="var(--surface)" stroke="${s.color}" stroke-width="2"/>`; });
  });
  svg += `<line id="cl${id}" y1="${pt}" y2="${H - pb}" stroke="var(--primary)" stroke-opacity=".35" style="display:none"/><rect id="ov${id}" x="${pl}" y="${pt}" width="${W - pl - pr}" height="${H - pt - pb}" fill="transparent"/></svg>`;
  const tip = h('div', { class: 'tip' });
  el.replaceChildren(); el.classList.add('chart'); el.innerHTML = svg; el.append(tip);
  const ov = el.querySelector('#ov' + id), cl = el.querySelector('#cl' + id);
  ov.addEventListener('mousemove', e => {
    const r = el.getBoundingClientRect();
    const px = (e.clientX - r.left) * W / r.width;
    const i = Math.max(0, Math.min(labels.length - 1, Math.round((px - pl) / ((W - pl - pr) / Math.max(1, labels.length - 1)))));
    cl.setAttribute('x1', x(i)); cl.setAttribute('x2', x(i)); cl.style.display = '';
    tip.style.display = 'block';
    tip.style.left = (x(i) * r.width / W) + 'px'; tip.style.top = (y(Math.max(...series.map(s => s.data[i]))) * r.height / H) + 'px';
    tip.innerHTML = `<b>${labels[i]}</b>` + series.map(s => `<div><span style="color:${s.color}">●</span> ${s.name}: ${money(s.data[i])}</div>`).join('');
  });
  ov.addEventListener('mouseleave', () => { tip.style.display = 'none'; cl.style.display = 'none'; });
}
function donut(el, parts, centerTop, centerBottom) {
  const total = parts.reduce((a, p) => a + p.value, 0) || 1, R = 54, C = 2 * Math.PI * R;
  let off = 0, arcs = '';
  parts.forEach(p => {
    const len = C * p.value / total;
    arcs += `<circle r="${R}" cx="70" cy="70" fill="none" stroke="${p.color}" stroke-width="16" stroke-dasharray="${len} ${C - len}" stroke-dashoffset="${-off}" transform="rotate(-90 70 70)" stroke-linecap="butt"/>`;
    off += len;
  });
  const wrap = h('div', { class: 'donut-wrap' });
  const svg = h('div', { html: `<svg width="150" height="150" viewBox="0 0 140 140"><circle r="${R}" cx="70" cy="70" fill="none" stroke="var(--border)" stroke-width="16"/>${arcs}<text x="70" y="68" text-anchor="middle" font-size="22" font-weight="800" fill="var(--text)">${centerTop}</text><text x="70" y="86" text-anchor="middle" font-size="10.5" fill="var(--muted)">${centerBottom}</text></svg>` });
  wrap.append(svg, h('div', { class: 'donut-legend' }, parts.map(p => h('div', null, h('i', { style: { background: p.color } }), `${p.label}: `, h('b', null, p.value)))));
  el.replaceChildren(wrap);
}
