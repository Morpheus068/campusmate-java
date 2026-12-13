// Reusable UI helpers: escaping, icons, badges, tables, modals, forms, toasts, markdown.
import { ApiError } from './api.js';

/** Escape text before putting it into HTML (prevents XSS). */
export function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

const ICONS = {
  home: '<path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  book: '<path d="M4 4.5A2.5 2.5 0 0 1 6.5 2H20v17H6.5A2.5 2.5 0 0 0 4 21.5z"/><path d="M4 21.5A2.5 2.5 0 0 1 6.5 19H20"/>',
  calendar: '<rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/>',
  check: '<path d="M20 6 9 17l-5-5"/>',
  checkCircle: '<circle cx="12" cy="12" r="9"/><path d="m8.5 12 2.5 2.5 4.5-5"/>',
  clipboard: '<rect x="5" y="4" width="14" height="18" rx="2"/><path d="M9 4V2h6v2M9 11h6M9 15h4"/>',
  file: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M8 13h8M8 17h5"/>',
  award: '<circle cx="12" cy="8" r="6"/><path d="M8.2 13 7 22l5-3 5 3-1.2-9"/>',
  calc: '<rect x="4" y="2" width="16" height="20" rx="2"/><path d="M8 6h8M8 11h.01M12 11h.01M16 11h.01M8 15h.01M12 15h.01M16 15h.01M8 19h8"/>',
  bell: '<path d="M18 8a6 6 0 1 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0"/>',
  megaphone: '<path d="M3 11v2a1 1 0 0 0 1 1h3l5 4V6L7 10H4a1 1 0 0 0-1 1zM16 8a5 5 0 0 1 0 8M19 5a9 9 0 0 1 0 14"/>',
  alarm: '<circle cx="12" cy="13" r="8"/><path d="M12 9v4l2 2M5 3 2 6M22 6l-3-3"/>',
  star: '<path d="m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z"/>',
  sparkles: '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9zM19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9zM5 2l.7 1.6L7.3 4.3l-1.6.7L5 6.6l-.7-1.6L2.7 4.3l1.6-.7z"/>',
  users: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.9M16 3.1a4 4 0 0 1 0 7.8"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
  building: '<rect x="4" y="2" width="16" height="20" rx="1"/><path d="M9 22v-4h6v4M8 6h.01M12 6h.01M16 6h.01M8 10h.01M12 10h.01M16 10h.01M8 14h.01M12 14h.01M16 14h.01"/>',
  layers: '<path d="m12 2 10 5-10 5L2 7z"/><path d="m2 17 10 5 10-5M2 12l10 5 10-5"/>',
  grid: '<rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>',
  list: '<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',
  settings: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/>',
  upload: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M17 8l-5-5-5 5M12 3v12"/>',
  download: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m21 21-4.3-4.3"/>',
  menu: '<path d="M3 6h18M3 12h18M3 18h18"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  edit: '<path d="M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',
  trash: '<path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/>',
  x: '<path d="M18 6 6 18M6 6l12 12"/>',
  logout: '<path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"/>',
  key: '<circle cx="7.5" cy="15.5" r="5.5"/><path d="m21 2-9.6 9.6M15.5 7.5l3 3L22 7l-3-3"/>',
  send: '<path d="M22 2 11 13M22 2l-7 20-4-9-9-4z"/>',
  copy: '<rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  zap: '<path d="M13 2 3 14h9l-1 8 10-12h-9z"/>',
  activity: '<path d="M22 12h-4l-3 9L9 3l-3 9H2"/>',
  inbox: '<path d="M22 12h-6l-2 3h-4l-2-3H2"/><path d="M5.5 5.1 2 12v6a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-6l-3.5-6.9A2 2 0 0 0 16.8 4H7.2a2 2 0 0 0-1.7 1.1z"/>',
  trending: '<path d="m23 6-9.5 9.5-5-5L1 18"/><path d="M17 6h6v6"/>',
};

export function icon(name) {
  return `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ICONS.file}</svg>`;
}

// ------------------------------------------------------------- formatting
const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export function parseDate(v) {
  if (!v) return null;
  const s = String(v);
  return new Date(s.length === 10 ? s + 'T00:00:00' : s);
}
export function fmtDate(v) {
  const d = parseDate(v);
  return d ? `${d.getDate()} ${MONTHS[d.getMonth()]} ${d.getFullYear()}` : '—';
}
export function fmtDateTime(v) {
  const d = parseDate(v);
  if (!d) return '—';
  return `${fmtDate(v)}, ${fmtTime(d)}`;
}
export function fmtTime(v) {
  if (!v) return '';
  if (typeof v === 'string' && v.length <= 8) {
    const [h, m] = v.split(':').map(Number);
    return `${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')} ${h >= 12 ? 'PM' : 'AM'}`;
  }
  const d = v instanceof Date ? v : parseDate(v);
  return fmtTime(`${d.getHours()}:${d.getMinutes()}`);
}
export function dayName(v) { const d = parseDate(v); return d ? DAYS[d.getDay()] : ''; }
export function monthShort(v) { const d = parseDate(v); return d ? MONTHS[d.getMonth()] : ''; }
export function timeAgo(v) {
  const d = parseDate(v);
  if (!d) return '';
  const s = (Date.now() - d.getTime()) / 1000;
  if (s < 60) return 'just now';
  if (s < 3600) return `${Math.floor(s / 60)} min ago`;
  if (s < 86400) return `${Math.floor(s / 3600)} h ago`;
  if (s < 604800) return `${Math.floor(s / 86400)} d ago`;
  return fmtDate(v);
}
export function inDays(n) {
  if (n === 0) return 'Today';
  if (n === 1) return 'Tomorrow';
  if (n < 0) return `${-n} days ago`;
  return `In ${n} days`;
}
export function num(v, digits = 2) {
  if (v === null || v === undefined || v === '') return '—';
  const n = Number(v);
  return Number.isInteger(n) ? String(n) : n.toFixed(digits);
}
export const titleCase = (s) => String(s ?? '').toLowerCase().replace(/_/g, ' ').replace(/^\w/, (c) => c.toUpperCase());
/** For <input type="datetime-local"> */
export const toLocalInput = (v) => (v ? String(v).slice(0, 16) : '');

// ------------------------------------------------------------- small widgets
const BADGE_TONES = {
  ENROLLED: 'green', COMPLETED: 'green', PUBLISHED: 'green', APPROVED: 'blue', SUBMITTED: 'blue', PRESENT: 'green',
  PENDING_APPROVAL: 'amber', DRAFT: '', IN_PROGRESS: 'amber', NOT_STARTED: '', LATE: 'amber', EXCUSED: '',
  REJECTED: 'red', DROPPED: '', ABSENT: 'red', CLOSED: 'red', APPROVAL_REQUIRED: 'amber', OPEN: 'green',
  AUTOMATION: 'blue', AI: 'violet', MANUAL: '', MIDTERM: 'violet', FINAL: 'red', QUIZ: 'blue', CLASS_TEST: 'blue',
  PRACTICAL: 'amber', VIVA: 'amber', EXAM: 'violet', ASSIGNMENT: 'blue', CLASS: 'green', PERSONAL: '',
};
export function badge(value, tone) {
  const t = tone ?? BADGE_TONES[value] ?? '';
  const label = value === 'AI' ? 'AI' : titleCase(value);
  return `<span class="badge ${t}">${esc(label)}</span>`;
}

export function bar(percent, min = 75) {
  const p = Math.max(0, Math.min(100, Number(percent) || 0));
  const tone = p >= min + 10 ? 'good' : p >= min ? 'warn' : 'bad';
  return `<div class="bar ${tone}" role="progressbar" aria-valuenow="${p}" aria-valuemin="0" aria-valuemax="100"><span style="width:${p}%"></span></div>`;
}

export function stat(label, value, sub = '', warn = false) {
  return `<div class="panel stat ${warn ? 'warn' : ''}"><div class="stat-label">${esc(label)}</div><div class="stat-value">${esc(value)}</div>${sub ? `<div class="stat-sub">${esc(sub)}</div>` : ''}</div>`;
}

export function empty(title, text = '', iconName = 'inbox', action = '') {
  return `<div class="empty">${icon(iconName)}<b>${esc(title)}</b>${text ? `<div>${esc(text)}</div>` : ''}${action ? `<div style="margin-top:12px">${action}</div>` : ''}</div>`;
}

export const loading = () => '<div class="loading"><span class="spinner" aria-label="Loading"></span></div>';

export function errorBox(err) {
  const list = err?.errors?.length ? `<ul>${err.errors.map((e) => `<li>${esc(e)}</li>`).join('')}</ul>` : '';
  return `<div class="alert error" role="alert">${esc(err?.message || 'Something went wrong')}${list}</div>`;
}

export function panel(title, body, actions = '', flush = false) {
  return `<section class="panel">${title || actions ? `<div class="panel-head"><h2>${esc(title)}</h2><div class="row">${actions}</div></div>` : ''}<div class="panel-body ${flush ? 'flush' : ''}">${body}</div></section>`;
}

/**
 * Renders a table. columns: [{label, render(row) => html, cls}]
 */
export function table(columns, rows, emptyText = 'Nothing here yet') {
  if (!rows || rows.length === 0) return empty(emptyText);
  return `<div class="table-wrap"><table><thead><tr>${columns.map((c) => `<th class="${c.cls || ''}">${esc(c.label)}</th>`).join('')}</tr></thead>
  <tbody>${rows.map((r) => `<tr>${columns.map((c) => `<td class="${c.cls || ''}">${c.render(r)}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
}

export function tabs(items, active) {
  return `<div class="tabs" role="tablist">${items.map(([k, l]) => `<button role="tab" data-tab="${k}" class="${k === active ? 'active' : ''}" aria-selected="${k === active}">${esc(l)}</button>`).join('')}</div>`;
}

// ------------------------------------------------------------- toasts
export function toast(message, type = 'success') {
  const root = document.getElementById('toasts');
  if (!root) return;
  const el = document.createElement('div');
  el.className = `toast ${type}`;
  el.textContent = message;
  root.appendChild(el);
  setTimeout(() => el.remove(), 4200);
}

export function toastError(err) {
  const extra = err?.errors?.length ? `: ${err.errors.slice(0, 3).join('; ')}` : '';
  toast((err?.message || 'Something went wrong') + extra, 'error');
}

// ------------------------------------------------------------- modals & forms
let openModal = null;

export function closeModal() {
  if (openModal) { openModal.remove(); openModal = null; }
}

export function modal({ title, body, footer = '', wide = false, onMount }) {
  closeModal();
  const wrap = document.createElement('div');
  wrap.className = 'modal-backdrop';
  wrap.innerHTML = `<div class="modal ${wide ? 'wide' : ''}" role="dialog" aria-modal="true" aria-label="${esc(title)}">
    <div class="modal-head"><h2>${esc(title)}</h2><button class="icon-btn" data-close aria-label="Close">${icon('x')}</button></div>
    <div class="modal-body">${body}</div>${footer ? `<div class="modal-foot">${footer}</div>` : ''}</div>`;
  wrap.addEventListener('click', (e) => { if (e.target === wrap || e.target.closest('[data-close]')) closeModal(); });
  wrap.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(); });
  document.body.appendChild(wrap);
  openModal = wrap;
  const first = wrap.querySelector('input, select, textarea, button:not([data-close])');
  if (first) first.focus();
  if (onMount) onMount(wrap);
  return wrap;
}

export function confirmDialog(message, confirmLabel = 'Confirm', danger = true) {
  return new Promise((resolve) => {
    const m = modal({
      title: 'Please confirm',
      body: `<p>${esc(message)}</p>`,
      footer: `<button class="btn" data-close>Cancel</button><button class="btn ${danger ? 'btn-danger' : 'btn-primary'}" data-ok>${esc(confirmLabel)}</button>`,
    });
    m.querySelector('[data-ok]').addEventListener('click', () => { closeModal(); resolve(true); });
    m.addEventListener('click', (e) => { if (e.target.closest('[data-close]') || e.target === m) resolve(false); });
  });
}

/** Renders one form field. f = {name, label, type, options:[[value,label]], value, required, hint, full, placeholder, min, max, step} */
export function field(f) {
  const id = `f-${f.name}`;
  const v = f.value ?? '';
  const req = f.required ? 'required' : '';
  let input;
  if (f.type === 'select') {
    input = `<select id="${id}" name="${f.name}" ${req}>${f.placeholder !== false ? `<option value="">${esc(f.placeholder || 'Select…')}</option>` : ''}${(f.options || [])
      .map(([val, lab]) => `<option value="${esc(val)}" ${String(val) === String(v) ? 'selected' : ''}>${esc(lab)}</option>`).join('')}</select>`;
  } else if (f.type === 'textarea') {
    input = `<textarea id="${id}" name="${f.name}" ${req} placeholder="${esc(f.placeholder || '')}">${esc(v)}</textarea>`;
  } else if (f.type === 'checkbox') {
    return `<div class="field ${f.full ? 'full' : ''}"><label class="check"><input type="checkbox" name="${f.name}" ${v ? 'checked' : ''}> ${esc(f.label)}</label></div>`;
  } else {
    input = `<input id="${id}" name="${f.name}" type="${f.type || 'text'}" value="${esc(v)}" ${req} ${f.min !== undefined ? `min="${f.min}"` : ''} ${f.max !== undefined ? `max="${f.max}"` : ''} ${f.step ? `step="${f.step}"` : ''} placeholder="${esc(f.placeholder || '')}" ${f.autocomplete ? `autocomplete="${f.autocomplete}"` : ''}>`;
  }
  return `<div class="field ${f.full ? 'full' : ''}"><label for="${id}">${esc(f.label)}${f.required ? ' *' : ''}</label>${input}${f.hint ? `<div class="field-hint">${esc(f.hint)}</div>` : ''}</div>`;
}

/** Reads a form into a plain object (numbers stay strings; the server validates). */
export function readForm(form) {
  const out = {};
  form.querySelectorAll('input, select, textarea').forEach((el) => {
    if (!el.name) return;
    if (el.type === 'checkbox') out[el.name] = el.checked;
    else out[el.name] = el.value;
  });
  return out;
}

/**
 * A modal with a form. onSubmit(values) should call the API; server
 * validation errors are shown inside the modal.
 */
export function formModal({ title, fields, submitLabel = 'Save', onSubmit, wide = false, intro = '', extraHtml = '', onMount }) {
  const m = modal({
    title, wide,
    body: `${intro ? `<p class="muted">${esc(intro)}</p>` : ''}<div data-errors></div><form class="form-grid" novalidate>${fields.map(field).join('')}${extraHtml}<button type="submit" class="hidden"></button></form>`,
    footer: `<button class="btn" data-close>Cancel</button><button class="btn btn-primary" data-submit>${esc(submitLabel)}</button>`,
    onMount,
  });
  const form = m.querySelector('form');
  const btn = m.querySelector('[data-submit]');
  const submit = async (e) => {
    e?.preventDefault();
    btn.disabled = true;
    m.querySelector('[data-errors]').innerHTML = '';
    try {
      await onSubmit(readForm(form), form);
      closeModal();
    } catch (err) {
      m.querySelector('[data-errors]').innerHTML = errorBox(err instanceof ApiError ? err : { message: String(err.message || err) });
      m.querySelector('.modal-body').scrollTop = 0;
    } finally {
      btn.disabled = false;
    }
  };
  btn.addEventListener('click', submit);
  form.addEventListener('submit', submit);
  return m;
}

// ------------------------------------------------------------- markdown
/** Small, safe markdown renderer for AI answers (escape first, then format). */
export function markdown(src) {
  const blocks = [];
  let text = String(src ?? '').replace(/```(\w*)\n?([\s\S]*?)```/g, (_, lang, code) => {
    blocks.push(`<pre><code class="lang-${esc(lang)}">${esc(code.replace(/\n$/, ''))}</code></pre>`);
    return `\u0000${blocks.length - 1}\u0000`;
  });
  text = esc(text);
  const inline = (s) => s
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[\s(])\*([^*\s][^*]*)\*/g, '$1<em>$2</em>')
    .replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>');
  const lines = text.split('\n');
  const out = [];
  let list = null;
  let para = [];
  const flushPara = () => { if (para.length) { out.push(`<p>${inline(para.join('<br>'))}</p>`); para = []; } };
  const flushList = () => { if (list) { out.push(`<${list.type}>${list.items.map((i) => `<li>${inline(i)}</li>`).join('')}</${list.type}>`); list = null; } };
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i];
    const t = line.trim();
    if (/^\u0000\d+\u0000$/.test(t)) { flushPara(); flushList(); out.push(t); continue; }
    if (!t) { flushPara(); flushList(); continue; }
    const h = t.match(/^(#{1,4})\s+(.*)$/);
    if (h) { flushPara(); flushList(); out.push(`<h${Math.min(4, h[1].length + 2)}>${inline(h[2])}</h${Math.min(4, h[1].length + 2)}>`); continue; }
    if (t.startsWith('|') && lines[i + 1] && /^\s*\|?\s*:?-{2,}/.test(lines[i + 1])) {
      flushPara(); flushList();
      const cells = (r) => r.trim().replace(/^\||\|$/g, '').split('|').map((c) => inline(c.trim()));
      const head = cells(t);
      i++;
      const body = [];
      while (lines[i + 1] && lines[i + 1].trim().startsWith('|')) { i++; body.push(cells(lines[i])); }
      out.push(`<div class="table-wrap"><table><thead><tr>${head.map((c) => `<th>${c}</th>`).join('')}</tr></thead><tbody>${body.map((r) => `<tr>${r.map((c) => `<td>${c}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`);
      continue;
    }
    const ul = t.match(/^[-*•]\s+(.*)$/);
    const ol = t.match(/^\d+[.)]\s+(.*)$/);
    if (ul || ol) {
      flushPara();
      const type = ul ? 'ul' : 'ol';
      if (!list || list.type !== type) { flushList(); list = { type, items: [] }; }
      list.items.push((ul || ol)[1]);
      continue;
    }
    flushList();
    para.push(t);
  }
  flushPara();
  flushList();
  return out.join('').replace(/\u0000(\d+)\u0000/g, (_, n) => blocks[Number(n)]);
}

/** Runs an async action from a button with a disabled state and toast. */
export async function act(button, fn, successMessage) {
  if (button) button.disabled = true;
  try {
    const res = await fn();
    toast(successMessage || res?.message || 'Done');
    return res;
  } catch (err) {
    toastError(err);
    return null;
  } finally {
    if (button) button.disabled = false;
  }
}
