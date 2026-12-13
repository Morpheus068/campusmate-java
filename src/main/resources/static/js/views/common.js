// Pages every role has (reminders, announcements, notifications) + shared view helpers.
import { api } from '../api.js';
import {
  esc, icon, badge, empty, table, panel, fmtDate, fmtDateTime, timeAgo, toLocalInput, formModal, confirmDialog,
  toast, toastError, tabs, fmtTime, titleCase,
} from '../components.js';

// ---------------------------------------------------------------- helpers

/** The purple "ask CampusMate AI" strip shown on dashboards. */
export function aiStrip(prompts, placeholder = 'Ask CampusMate AI to plan, explain or do something for you…') {
  return `<div class="ai-strip"><div class="ai-icon">${icon('sparkles')}</div>
    <form data-ai-form><input name="q" placeholder="${esc(placeholder)}" aria-label="Ask CampusMate AI"><button class="btn btn-ai" type="submit">Ask</button></form>
    <div class="row">${prompts.map((p) => `<button type="button" class="chip" data-prompt="${esc(p)}">${esc(p)}</button>`).join('')}</div></div>`;
}

export function bindAiStrip(root) {
  const go = (q) => { if (q.trim()) window.location.hash = `#/ai?q=${encodeURIComponent(q.trim())}`; };
  root.querySelector('[data-ai-form]')?.addEventListener('submit', (e) => { e.preventDefault(); go(e.target.q.value); });
  root.querySelectorAll('[data-prompt]').forEach((b) => b.addEventListener('click', () => go(b.dataset.prompt)));
}

const WEEK = ['SATURDAY', 'SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'];

/** Weekly routine grid (Saturday-first week, as in Bangladesh). */
export function routineGrid(rows) {
  if (!rows.length) return empty('No classes scheduled', 'Your weekly routine will appear once you have courses.', 'calendar');
  const today = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'][new Date().getDay()];
  return `<div class="routine">${WEEK.map((d) => `<div class="routine-day ${d === today ? 'today' : ''}"><h3>${titleCase(d)}${d === today ? ' (today)' : ''}</h3>
    ${rows.filter((r) => r.day === d).map((r) => `<div class="routine-item"><b>${esc(r.code)}</b>${esc(fmtTime(r.start))} – ${esc(fmtTime(r.end))}<div class="muted">${esc(r.room)}</div><div class="muted">${esc(r.teacherName || '')}</div></div>`).join('') || '<div class="muted" style="font-size:.8rem">No classes</div>'}
  </div>`).join('')}</div>`;
}

/** Today's classes as a horizontal timeline; the current class is highlighted. */
export function todayTimeline(rows) {
  if (!rows.length) return `<p class="muted" style="margin:10px 0 0">No classes today. A good day to get ahead on assignments.</p>`;
  const now = new Date();
  const mins = now.getHours() * 60 + now.getMinutes();
  const toMin = (t) => { const [h, m] = t.split(':').map(Number); return h * 60 + m; };
  return `<div class="timeline">${rows.map((r) => {
    const s = toMin(r.start), e = toMin(r.end);
    const st = mins >= e ? 'done' : mins >= s ? 'now' : '';
    return `<div class="slot ${st}">${st === 'now' ? '<span class="tag">Now</span>' : st === 'done' ? '<span class="tag">Done</span>' : ''}
      <div class="time">${esc(fmtTime(r.start))} – ${esc(fmtTime(r.end))}</div><div class="what"><b>${esc(r.code)}</b> ${esc(r.title)}</div><div class="where">${esc(r.room)}</div></div>`;
  }).join('')}</div>`;
}

export function announcementList(items, canDelete = false) {
  if (!items.length) return empty('No announcements', 'Announcements for you will appear here.', 'megaphone');
  return `<ul class="list">${items.map((a) => `<li class="list-item"><div class="grow">
      <div class="spread"><b>${esc(a.title)}</b><span class="row">${a.pinned ? badge('Pinned', 'blue') : ''}${a.important ? badge('Important', 'red') : ''}</span></div>
      <p style="margin:4px 0 6px;white-space:pre-wrap">${esc(a.body)}</p>
      <small>${esc(a.authorName || '')} – ${esc(a.targetLabel || '')} – ${esc(timeAgo(a.createdAt))}</small>
    </div>${canDelete ? `<button class="btn btn-sm btn-ghost btn-danger" data-del-ann="${esc(a.id)}" aria-label="Delete">${icon('trash')}</button>` : ''}</li>`).join('')}</ul>`;
}

export function bindAnnouncementDelete(root, base, reload) {
  root.querySelectorAll('[data-del-ann]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Delete this announcement?', 'Delete'))) return;
    try { await api.del(`${base}/${b.dataset.delAnn}`); toast('Announcement deleted'); reload(); } catch (err) { toastError(err); }
  }));
}

// ---------------------------------------------------------------- reminders

async function remindersPage(ctx) {
  const show = ctx.params.get('show') || 'open';
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} New reminder</button>`;
  const list = await api.get(`/api/reminders${show === 'all' ? '?all=true' : ''}`);
  const now = Date.now();
  ctx.body.innerHTML = `${tabs([['open', 'To do'], ['all', 'All, including done']], show)}
  <div class="alert info">Reminders marked <b>Auto-pilot</b> were added automatically for upcoming exams and deadlines. <b>AI</b> reminders were created by CampusMate AI when you asked it to plan.</div>
  ${panel('', list.length ? `<ul class="list">${list.map((r) => {
    const overdue = !r.completed && r.dueAt && new Date(r.dueAt).getTime() < now;
    return `<li class="list-item"><input type="checkbox" aria-label="Mark done" data-toggle="${esc(r.id)}" ${r.completed ? 'checked' : ''} style="width:18px;height:18px;min-height:0;margin-top:3px">
      <div class="grow"><b style="${r.completed ? 'text-decoration:line-through;color:#94A3B8' : ''}">${esc(r.title)}</b>
      ${r.notes ? `<div class="muted">${esc(r.notes)}</div>` : ''}
      <div class="row" style="margin-top:4px">${badge(r.category)}${r.source === 'AUTOMATION' ? badge('Auto-pilot', 'blue') : r.source === 'AI' ? badge('AI') : ''}
      <small style="${overdue ? 'color:#DC2626' : ''}">${r.dueAt ? (overdue ? 'Overdue: ' : 'Due ') + esc(fmtDateTime(r.dueAt)) : 'No due date'}</small></div></div>
      <button class="btn btn-sm btn-ghost" data-edit="${esc(r.id)}" aria-label="Edit">${icon('edit')}</button>
      <button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(r.id)}" aria-label="Delete">${icon('trash')}</button></li>`;
  }).join('')}</ul>` : empty('Nothing to remember', 'Create a reminder or ask CampusMate AI to plan your week.', 'alarm'), '', true)}`;

  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/reminders${b.dataset.tab === 'all' ? '?show=all' : ''}`; }));
  const open = (r = {}) => formModal({
    title: r.id ? 'Edit reminder' : 'New reminder', submitLabel: r.id ? 'Save changes' : 'Create reminder',
    fields: [
      { name: 'title', label: 'Title', required: true, full: true, value: r.title },
      { name: 'category', label: 'Category', type: 'select', placeholder: false, value: r.category || 'PERSONAL', options: ['CLASS', 'ASSIGNMENT', 'EXAM', 'PERSONAL'].map((c) => [c, titleCase(c)]) },
      { name: 'dueAt', label: 'Due', type: 'datetime-local', value: toLocalInput(r.dueAt) },
      { name: 'notes', label: 'Notes', type: 'textarea', full: true, value: r.notes },
    ],
    onSubmit: async (v) => {
      if (r.id) await api.put(`/api/reminders/${r.id}`, v); else await api.post('/api/reminders', v);
      toast(r.id ? 'Reminder saved' : 'Reminder created');
      ctx.reload();
    },
  });
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => open());
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => open(list.find((x) => x.id === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-toggle]').forEach((b) => b.addEventListener('change', async () => {
    try { await api.post(`/api/reminders/${b.dataset.toggle}/toggle`); ctx.reload(); } catch (err) { toastError(err); }
  }));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Delete this reminder?', 'Delete'))) return;
    try { await api.del(`/api/reminders/${b.dataset.del}`); toast('Reminder deleted'); ctx.reload(); } catch (err) { toastError(err); }
  }));
}

// ---------------------------------------------------------------- announcements / notifications

async function announcementsPage(ctx) {
  const items = await api.get('/api/announcements');
  ctx.body.innerHTML = panel('', announcementList(items), '', true);
}

async function notificationsPage(ctx) {
  ctx.actions.innerHTML = `<button class="btn" data-readall>${icon('check')} Mark all as read</button>`;
  const d = await api.get('/api/notifications?limit=200');
  ctx.body.innerHTML = panel('', d.items.length ? `<ul class="list">${d.items.map((n) => `<li class="list-item" style="${n.read ? '' : 'background:#EFF4FF'}">
      <div class="grow"><div class="spread"><b>${esc(n.title)}</b><small>${esc(timeAgo(n.createdAt))}</small></div>
      <div class="muted">${esc(n.message || '')}</div>
      <div class="row" style="margin-top:6px">${badge(titleCase(n.type), '')}${n.link ? `<a href="${esc(n.link)}" data-open="${esc(n.id)}">Open</a>` : ''}
      ${n.read ? '' : `<button class="btn btn-sm btn-ghost" data-read="${esc(n.id)}">Mark as read</button>`}</div></div>
      <button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(n.id)}" aria-label="Delete">${icon('trash')}</button></li>`).join('')}</ul>`
    : empty('No notifications', 'You will be notified about exams, assignments, results and more.', 'bell'), '', true);
  ctx.actions.querySelector('[data-readall]').addEventListener('click', async () => { await api.post('/api/notifications/read-all'); ctx.refreshUnread(); ctx.reload(); });
  ctx.body.querySelectorAll('[data-read], [data-open]').forEach((b) => b.addEventListener('click', async () => {
    await api.post(`/api/notifications/${b.dataset.read || b.dataset.open}/read`).catch(() => {});
    ctx.refreshUnread();
    if (b.dataset.read) ctx.reload();
  }));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    try { await api.del(`/api/notifications/${b.dataset.del}`); ctx.refreshUnread(); ctx.reload(); } catch (err) { toastError(err); }
  }));
}

export const commonRoutes = {
  reminders: { title: 'Reminders', subtitle: 'Your personal to-do list for classes, assignments and exams.', render: remindersPage },
  announcements: { title: 'Announcements', render: announcementsPage },
  notifications: { title: 'Notifications', render: notificationsPage },
};

export { fmtDate, table };
