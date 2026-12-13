// App shell: loads the session, builds the role-based sidebar, runs the hash router,
// and handles the top bar (search, notifications, profile menu).
import { api, setCsrf } from './api.js';
import { esc, icon, timeAgo, toast, toastError, formModal, empty } from './components.js';
import { studentRoutes } from './views/student.js';
import { teacherRoutes } from './views/teacher.js';
import { adminRoutes } from './views/admin.js';
import { commonRoutes } from './views/common.js';
import { aiRoutes } from './views/ai.js';

const NAV = {
  STUDENT: [
    ['', [['student/dashboard', 'Overview', 'home'], ['student/courses', 'Courses', 'book'], ['student/routine', 'Class routine', 'calendar'],
      ['student/attendance', 'Attendance', 'checkCircle'], ['student/examinations', 'Examinations', 'clipboard'],
      ['student/assignments', 'Assignments', 'file'], ['student/results', 'Results & CGPA', 'award'], ['student/planner', 'CGPA planner', 'calc']]],
    ['Personal', [['reminders', 'Reminders', 'alarm'], ['announcements', 'Announcements', 'megaphone'], ['notifications', 'Notifications', 'bell'],
      ['student/feedback', 'Teacher feedback', 'star']]],
    ['Assistant', [['ai', 'CampusMate AI', 'sparkles']]],
  ],
  TEACHER: [
    ['', [['teacher/dashboard', 'Overview', 'home'], ['teacher/courses', 'My courses', 'book'], ['teacher/routine', 'Class routine', 'calendar'],
      ['teacher/attendance', 'Attendance', 'checkCircle'], ['teacher/assignments', 'Assignments', 'file'], ['teacher/examinations', 'Examinations', 'clipboard'],
      ['teacher/marks', 'Marks', 'award'], ['teacher/performance', 'Student performance', 'trending'], ['teacher/announcements', 'Announcements', 'megaphone']]],
    ['Personal', [['reminders', 'Reminders', 'alarm'], ['notifications', 'Notifications', 'bell']]],
    ['Assistant', [['ai', 'CampusMate AI', 'sparkles']]],
  ],
  ADMIN: [
    ['', [['admin/dashboard', 'Overview', 'home']]],
    ['People', [['admin/students', 'Students', 'users'], ['admin/teachers', 'Teachers', 'user']]],
    ['Academic', [['admin/departments', 'Departments', 'building'], ['admin/programs', 'Programs', 'layers'], ['admin/semesters', 'Semesters', 'calendar'],
      ['admin/courses', 'Courses', 'book'], ['admin/routine', 'Class routine', 'grid'], ['admin/enrollments', 'Enrollments', 'list']]],
    ['Assessment', [['admin/examinations', 'Examinations', 'clipboard'], ['admin/assignments', 'Assignments', 'file'], ['admin/marks', 'Marks & results', 'award']]],
    ['Communication', [['admin/announcements', 'Announcements', 'megaphone'], ['notifications', 'Notifications', 'bell']]],
    ['System', [['admin/automation', 'Auto-pilot', 'zap'], ['admin/data', 'Import & export', 'upload'], ['admin/roles', 'Roles & permissions', 'shield'],
      ['admin/audit', 'Audit log', 'activity'], ['admin/feedback', 'Teacher feedback', 'star'], ['admin/settings', 'Settings', 'settings']]],
    ['Assistant', [['ai', 'CampusMate AI', 'sparkles']]],
  ],
};

const ROUTES = { ...studentRoutes, ...teacherRoutes, ...adminRoutes, ...commonRoutes, ...aiRoutes };
const HOME = { STUDENT: 'student/dashboard', TEACHER: 'teacher/dashboard', ADMIN: 'admin/dashboard' };

const state = { session: null, unread: 0 };
const content = document.getElementById('content');

async function boot() {
  try {
    const res = await fetch('/api/auth/me', { credentials: 'same-origin' });
    if (!res.ok) { window.location.href = '/'; return; }
    state.session = (await res.json()).data;
  } catch {
    content.innerHTML = '<div class="alert error">Cannot reach the CampusMate server. Start it with run.bat / ./run.sh and reload.</div>';
    return;
  }
  setCsrf(state.session.csrfToken);
  renderShell();
  window.addEventListener('hashchange', route);
  route();
  refreshUnread();
  setInterval(refreshUnread, 60000);
}

function renderShell() {
  const { user, role, universityName } = state.session;
  document.getElementById('uni-name').textContent = universityName;
  document.getElementById('nav').innerHTML = NAV[role].map(([group, items]) => `
    <div class="nav-group">${group ? `<div class="nav-group-title">${esc(group)}</div>` : ''}
      ${items.map(([path, label, ic]) => `<a href="#/${path}" data-path="${path}" class="${path === 'ai' ? 'ai-link' : ''}">${icon(ic)}<span>${esc(label)}</span></a>`).join('')}
    </div>`).join('');
  document.getElementById('sidebar-foot').textContent = `Signed in as ${user.roleLabel.toLowerCase()}`;
  document.getElementById('menu-btn').innerHTML = icon('menu');
  document.getElementById('search-icon').outerHTML = icon('search');
  document.getElementById('global-search').placeholder = role === 'ADMIN' ? 'Search courses, students, teachers…' : 'Search courses…';
  document.getElementById('user-btn').innerHTML = `<span class="avatar">${esc(user.initials)}</span><span class="who"><b>${esc(user.fullName)}</b><span>${esc(user.code || user.roleLabel)}</span></span>`;
  renderBell();

  const shell = document.getElementById('shell');
  document.getElementById('menu-btn').addEventListener('click', () => toggleDrawer(true));
  document.getElementById('nav').addEventListener('click', () => toggleDrawer(false));
  function toggleDrawer(open) {
    shell.classList.toggle('drawer-open', open);
    document.querySelector('.drawer-scrim')?.remove();
    if (open) {
      const scrim = document.createElement('div');
      scrim.className = 'drawer-scrim';
      scrim.addEventListener('click', () => toggleDrawer(false));
      document.body.appendChild(scrim);
    }
  }

  document.getElementById('notif-btn').addEventListener('click', (e) => { e.stopPropagation(); openNotifications(); });
  document.getElementById('user-btn').addEventListener('click', (e) => { e.stopPropagation(); openUserMenu(); });
  document.addEventListener('click', (e) => {
    if (!e.target.closest('.dropdown')) document.getElementById('dropdown-root').innerHTML = '';
    if (!e.target.closest('.search')) document.getElementById('search-results').classList.add('hidden');
  });
  setupSearch();
}

function renderBell() {
  document.getElementById('notif-btn').innerHTML = icon('bell') + (state.unread ? `<span class="dot-count">${state.unread > 99 ? '99+' : state.unread}</span>` : '');
}

export async function refreshUnread() {
  try {
    const d = await api.get('/api/notifications?limit=1');
    state.unread = d.unread;
    renderBell();
  } catch { /* ignore */ }
}

async function openNotifications() {
  const root = document.getElementById('dropdown-root');
  root.innerHTML = `<div class="dropdown" role="dialog" aria-label="Notifications"><div class="dropdown-head"><b>Notifications</b><button class="btn btn-sm btn-ghost" data-readall>Mark all as read</button></div><div data-list><div class="loading"><span class="spinner"></span></div></div></div>`;
  const d = await api.get('/api/notifications?limit=12');
  const list = root.querySelector('[data-list]');
  if (!list) return;
  list.innerHTML = d.items.length ? d.items.map((n) => `<div class="notif ${n.read ? '' : 'unread'}" data-id="${esc(n.id)}" data-link="${esc(n.link || '')}" tabindex="0">
      <b>${esc(n.title)}</b><p>${esc(n.message || '')}</p><small>${esc(timeAgo(n.createdAt))}</small></div>`).join('')
    + `<a class="menu-item" href="#/notifications">See all notifications</a>`
    : empty('You are all caught up', 'New notifications will appear here.', 'bell');
  root.querySelector('[data-readall]').addEventListener('click', async () => { await api.post('/api/notifications/read-all'); root.innerHTML = ''; refreshUnread(); });
  list.addEventListener('click', async (e) => {
    const n = e.target.closest('.notif');
    if (!n) return;
    await api.post(`/api/notifications/${n.dataset.id}/read`).catch(() => {});
    root.innerHTML = '';
    refreshUnread();
    if (n.dataset.link) window.location.hash = n.dataset.link.replace(/^#/, '');
  });
}

function openUserMenu() {
  const root = document.getElementById('dropdown-root');
  const u = state.session.user;
  root.innerHTML = `<div class="dropdown narrow" role="menu">
    <div class="dropdown-head"><div><b>${esc(u.fullName)}</b><div class="muted">${esc(u.email || '')}</div></div></div>
    <button class="menu-item" data-act="password">${icon('key')} Change password</button>
    <button class="menu-item" data-act="logout">${icon('logout')} Sign out</button></div>`;
  root.querySelector('[data-act=password]').addEventListener('click', () => {
    root.innerHTML = '';
    formModal({
      title: 'Change password', submitLabel: 'Change password',
      fields: [
        { name: 'currentPassword', label: 'Current password', type: 'password', required: true, full: true, autocomplete: 'current-password' },
        { name: 'newPassword', label: 'New password', type: 'password', required: true, full: true, hint: 'At least 6 characters', autocomplete: 'new-password' },
      ],
      onSubmit: async (v) => { await api.post('/api/auth/change-password', v); toast('Password changed'); },
    });
  });
  root.querySelector('[data-act=logout]').addEventListener('click', async () => {
    try { await api.post('/api/auth/logout'); } catch { /* ignore */ }
    window.location.href = '/';
  });
}

function setupSearch() {
  const input = document.getElementById('global-search');
  const box = document.getElementById('search-results');
  let timer;
  input.addEventListener('input', () => {
    clearTimeout(timer);
    const q = input.value.trim();
    if (q.length < 2) { box.classList.add('hidden'); return; }
    timer = setTimeout(async () => {
      try {
        const results = await api.get(`/api/search?q=${encodeURIComponent(q)}`);
        box.innerHTML = results.length ? results.map((r) => `<a href="${esc(r.link)}"><b>${esc(r.title)}</b><div class="muted">${esc(r.type)}${r.subtitle ? ' – ' + esc(r.subtitle) : ''}</div></a>`).join('')
          : '<div class="empty" style="padding:16px">No matches</div>';
        box.classList.remove('hidden');
      } catch (err) { toastError(err); }
    }, 250);
  });
  box.addEventListener('click', () => { box.classList.add('hidden'); input.value = ''; });
}

// ------------------------------------------------------------------ router
async function route() {
  const role = state.session.role;
  let hash = window.location.hash.replace(/^#\/?/, '');
  const [path, query = ''] = hash.split('?');
  const target = path || HOME[role];
  const def = ROUTES[target];
  if (!path || !def || (def.roles && !def.roles.includes(role))) {
    window.location.replace(`#/${HOME[role]}`);
    return;
  }
  document.querySelectorAll('#nav a').forEach((a) => a.classList.toggle('active', a.dataset.path === target));
  document.title = `${def.title} · CampusMate`;
  document.getElementById('dropdown-root').innerHTML = '';

  const view = document.createElement('div');
  const crumbs = [state.session.user.roleLabel, ...(def.crumbs || []), def.title];
  view.innerHTML = `<div class="page-head"><div><div class="crumbs">${crumbs.map(esc).join(' / ')}</div><h1>${esc(def.title)}</h1>${def.subtitle ? `<p>${esc(def.subtitle)}</p>` : ''}</div><div class="page-actions" data-actions></div></div><div data-body><div class="loading"><span class="spinner"></span></div></div>`;
  content.replaceChildren(view);
  content.focus({ preventScroll: true });
  window.scrollTo(0, 0);
  const ctx = {
    session: state.session,
    user: state.session.user,
    params: new URLSearchParams(query),
    body: view.querySelector('[data-body]'),
    actions: view.querySelector('[data-actions]'),
    reload: () => route(),
    refreshUnread,
  };
  try {
    await def.render(ctx);
  } catch (err) {
    ctx.body.innerHTML = `<div class="alert error">${esc(err.message || 'Could not load this page')}${err.errors?.length ? `<ul>${err.errors.map((e) => `<li>${esc(e)}</li>`).join('')}</ul>` : ''}</div>`;
  }
}

boot();
