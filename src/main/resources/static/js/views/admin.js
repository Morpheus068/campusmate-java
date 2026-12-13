// Administrator pages.
import { api } from '../api.js';
import {
  esc, icon, badge, stat, empty, table, panel, tabs, fmtDate, fmtDateTime, fmtTime, num, titleCase, timeAgo,
  formModal, modal, confirmDialog, toast, toastError, act, errorBox, bar,
} from '../components.js';
import { aiStrip, bindAiStrip, routineGrid, announcementList, bindAnnouncementDelete } from './common.js';
import { examManager } from './teacher.js';

const R = ['ADMIN'];

/**
 * Generic list + create/edit/delete page (used for students, teachers, departments, ...).
 * cfg: {endpoint, noun, columns, fields(item, lookups), search, toBody(values)}
 */
async function crudPage(ctx, cfg) {
  const q = ctx.params.get('q') || '';
  const [items, lookups] = await Promise.all([api.get(cfg.listEndpoint || `${cfg.endpoint}${cfg.search ? `?q=${encodeURIComponent(q)}` : ''}`), api.get('/api/lookups')]);
  ctx.actions.innerHTML = `${cfg.extraActions || ''}<button class="btn btn-primary" data-new>${icon('plus')} Add ${esc(cfg.noun)}</button>`;
  ctx.body.innerHTML = `${cfg.search ? `<form class="row" data-search style="margin-bottom:14px"><input name="q" value="${esc(q)}" placeholder="Search ${esc(cfg.noun)}s" style="max-width:320px"><button class="btn">Search</button>${q ? `<a class="btn btn-ghost" href="#/${cfg.route}">Clear</a>` : ''}</form>` : ''}
  ${panel('', table([...cfg.columns, { label: '', render: (x) => `<div class="row" style="justify-content:flex-end;flex-wrap:nowrap">${cfg.rowActions ? cfg.rowActions(x) : ''}<button class="btn btn-sm btn-ghost" data-edit="${esc(x.id)}" aria-label="Edit">${icon('edit')}</button><button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(x.id)}" aria-label="Delete">${icon('trash')}</button></div>` }],
    items, `No ${cfg.noun}s yet`), `<span class="muted">${items.length} total</span>`, true)}`;
  ctx.body.querySelector('[data-search]')?.addEventListener('submit', (e) => { e.preventDefault(); window.location.hash = `#/${cfg.route}?q=${encodeURIComponent(e.target.q.value)}`; });
  const open = (item) => formModal({
    title: item ? `Edit ${cfg.noun}` : `Add ${cfg.noun}`, submitLabel: item ? 'Save changes' : `Add ${cfg.noun}`, wide: cfg.wide,
    fields: cfg.fields(item || {}, lookups),
    onSubmit: async (v) => {
      const body = cfg.toBody ? cfg.toBody(v, item) : v;
      if (item) await api.put(`${cfg.endpoint}/${item.id}`, body); else await api.post(cfg.endpoint, body);
      toast(item ? `${titleCase(cfg.noun)} updated` : `${titleCase(cfg.noun)} added`);
      ctx.reload();
    },
  });
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => open(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => open(items.find((x) => x.id === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog(`Delete this ${cfg.noun}? This cannot be undone.`, 'Delete'))) return;
    if (await act(b, () => api.del(`${cfg.endpoint}/${b.dataset.del}`))) ctx.reload();
  }));
  if (cfg.afterRender) cfg.afterRender(ctx, items, lookups);
}

const opts = (list, label = (x) => `${x.code} – ${x.name}`) => list.map((x) => [x.id, label(x)]);

function resetPasswordButtons(ctx) {
  ctx.body.querySelectorAll('[data-reset]').forEach((b) => b.addEventListener('click', () => formModal({
    title: 'Reset password', submitLabel: 'Reset password', intro: 'The user will be signed out everywhere and must use the new password.',
    fields: [{ name: 'password', label: 'New password', type: 'text', required: true, full: true, hint: 'At least 6 characters' }],
    onSubmit: async (v) => { await api.post(`/api/admin/users/${b.dataset.reset}/reset-password`, v); toast('Password reset'); },
  })));
}

// ---------------------------------------------------------------- dashboard
async function dashboard(ctx) {
  const d = await api.get('/api/admin/dashboard');
  const s = d.stats;
  ctx.body.innerHTML = `
  ${aiStrip(['Show pending enrollment requests', 'Which students have low attendance?', 'Run auto-pilot for all students', 'Give me a system overview'],
    'Ask CampusMate AI about the system or to handle approvals…')}
  <div class="stats">${stat('Students', s.students)}${stat('Teachers', s.teachers)}${stat('Courses this semester', s.courses)}${stat('Low attendance', s.lowAttendance, 'student-course pairs', s.lowAttendance > 0)}</div>
  <div class="grid grid-main"><div class="stack">
    ${panel('Needs your attention', `<ul class="list">
      <li class="list-item"><div class="grow"><b>${s.pendingEnrollments} enrollment request(s)</b><div class="muted">Students waiting for approval</div></div><a class="btn btn-sm" href="#/admin/enrollments">Review</a></li>
      <li class="list-item"><div class="grow"><b>${s.marksAwaitingApproval} assessment(s) submitted</b><div class="muted">Marks waiting for approval</div></div><a class="btn btn-sm" href="#/admin/marks">Review</a></li>
      <li class="list-item"><div class="grow"><b>${s.marksReadyToPublish} assessment(s) approved</b><div class="muted">Ready to publish to students</div></div><a class="btn btn-sm" href="#/admin/marks?tab=APPROVED">Publish</a></li></ul>`, '', true)}
    ${panel('Course seats this semester', d.courseFill.length ? d.courseFill.map((c) => `<div style="margin-bottom:10px"><div class="spread" style="font-size:.85rem"><b>${esc(c.code)}</b><span class="muted">${c.enrolled}/${c.capacity}</span></div>${bar(c.capacity ? (c.enrolled * 100) / c.capacity : 0, -100)}</div>`).join('') : empty('No courses'))}
  </div><div class="stack">
    ${panel('Current semester', d.semester ? `<b>${esc(d.semester.name)}</b><div class="muted">${esc(fmtDate(d.semester.startDate))} to ${esc(fmtDate(d.semester.endDate))}</div><div class="muted">Enrollment: ${esc(fmtDate(d.semester.enrollmentStart))} to ${esc(fmtDate(d.semester.enrollmentEnd))}</div>` : empty('No current semester', '', 'calendar', '<a class="btn btn-sm" href="#/admin/semesters">Set one</a>'))}
    ${panel('Students by department', table([{ label: 'Department', render: (r) => esc(r[0]) }, { label: 'Students', cls: 'num', render: (r) => r[1] }], Object.entries(d.studentsByDepartment)), '', true)}
    ${panel('Recent activity', d.recentAudit.length ? `<ul class="list">${d.recentAudit.map((l) => `<li class="list-item"><div class="grow"><b>${esc(titleCase(l.action))}</b><div class="muted">${esc(l.actorName)} – ${esc(l.details || '')}</div></div><small>${esc(timeAgo(l.createdAt))}</small></li>`).join('')}</ul>` : empty('No activity'), '<a class="btn btn-sm btn-ghost" href="#/admin/audit">Audit log</a>', true)}
  </div></div>`;
  bindAiStrip(ctx.body);
}

// ---------------------------------------------------------------- people
const students = (ctx) => crudPage(ctx, {
  route: 'admin/students', endpoint: '/api/admin/students', noun: 'student', search: true, wide: true,
  columns: [
    { label: 'Student', render: (s) => `<b>${esc(s.fullName)}</b><span class="sub">${esc(s.studentId)} – ${esc(s.username)}</span>` },
    { label: 'Department', render: (s) => esc(s.departmentCode) },
    { label: 'Batch / section', render: (s) => `${esc(s.batch || '-')} / ${esc(s.section || '-')}` },
    { label: 'Email', render: (s) => esc(s.email) },
    { label: 'Status', render: (s) => (s.active ? badge('Active', 'green') : badge('Inactive', 'red')) },
  ],
  rowActions: (s) => `<button class="btn btn-sm btn-ghost" data-reset="${esc(s.id)}" aria-label="Reset password">${icon('key')}</button>`,
  afterRender: resetPasswordButtons,
  fields: (s, l) => [
    { name: 'fullName', label: 'Full name', required: true, value: s.fullName },
    { name: 'studentId', label: 'Student ID', required: true, value: s.studentId, placeholder: '2024-1-60-001' },
    { name: 'username', label: 'Username', required: true, value: s.username },
    { name: 'email', label: 'Email', type: 'email', required: true, value: s.email },
    { name: 'password', label: s.id ? 'New password (leave blank to keep)' : 'Password', type: 'text', required: !s.id },
    { name: 'phone', label: 'Phone', value: s.phone },
    { name: 'departmentId', label: 'Department', type: 'select', required: true, value: s.departmentId, options: opts(l.departments) },
    { name: 'programId', label: 'Program', type: 'select', value: s.programId, options: opts(l.programs) },
    { name: 'semesterId', label: 'Current semester', type: 'select', value: s.semesterId || l.semesters.find((x) => x.current)?.id, options: l.semesters.map((x) => [x.id, x.name]) },
    { name: 'semesterNumber', label: 'Semester number', type: 'number', value: s.semesterNumber ?? 1, min: 1, max: 16 },
    { name: 'batch', label: 'Batch', value: s.batch },
    { name: 'section', label: 'Section', value: s.section },
    { name: 'active', label: 'Account active', type: 'checkbox', value: s.id ? s.active : true },
  ],
});

const teachers = (ctx) => crudPage(ctx, {
  route: 'admin/teachers', endpoint: '/api/admin/teachers', noun: 'teacher', search: true, wide: true,
  columns: [
    { label: 'Teacher', render: (t) => `<b>${esc(t.fullName)}</b><span class="sub">${esc(t.employeeId)} – ${esc(t.username)}</span>` },
    { label: 'Designation', render: (t) => esc(t.designation || '') },
    { label: 'Department', render: (t) => esc(t.departmentCode) },
    { label: 'Courses', cls: 'num', render: (t) => t.courseCount },
    { label: 'Status', render: (t) => (t.active ? badge('Active', 'green') : badge('Inactive', 'red')) },
  ],
  rowActions: (t) => `<button class="btn btn-sm btn-ghost" data-reset="${esc(t.id)}" aria-label="Reset password">${icon('key')}</button>`,
  afterRender: resetPasswordButtons,
  fields: (t, l) => [
    { name: 'fullName', label: 'Full name', required: true, value: t.fullName },
    { name: 'employeeId', label: 'Employee ID', required: true, value: t.employeeId },
    { name: 'username', label: 'Username', required: true, value: t.username },
    { name: 'email', label: 'Email', type: 'email', required: true, value: t.email },
    { name: 'password', label: t.id ? 'New password (leave blank to keep)' : 'Password', type: 'text', required: !t.id },
    { name: 'phone', label: 'Phone', value: t.phone },
    { name: 'departmentId', label: 'Department', type: 'select', required: true, value: t.departmentId, options: opts(l.departments) },
    { name: 'designation', label: 'Designation', value: t.designation, placeholder: 'Lecturer' },
    { name: 'office', label: 'Office', value: t.office },
    { name: 'active', label: 'Account active', type: 'checkbox', value: t.id ? t.active : true },
  ],
});

// ---------------------------------------------------------------- structure
const departments = (ctx) => crudPage(ctx, {
  route: 'admin/departments', endpoint: '/api/admin/departments', noun: 'department',
  columns: [
    { label: 'Code', render: (d) => `<b>${esc(d.code)}</b>` }, { label: 'Name', render: (d) => esc(d.name) },
    { label: 'Faculty', render: (d) => esc(d.faculty || '') }, { label: 'Courses', cls: 'num', render: (d) => d.courseCount },
    { label: 'Students', cls: 'num', render: (d) => d.studentCount },
  ],
  fields: (d) => [
    { name: 'code', label: 'Code', required: true, value: d.code }, { name: 'name', label: 'Name', required: true, value: d.name },
    { name: 'faculty', label: 'Faculty', full: true, value: d.faculty },
  ],
});

const programs = (ctx) => crudPage(ctx, {
  route: 'admin/programs', endpoint: '/api/admin/programs', noun: 'program',
  columns: [
    { label: 'Code', render: (p) => `<b>${esc(p.code)}</b>` }, { label: 'Name', render: (p) => esc(p.name) },
    { label: 'Department', render: (p) => esc(p.departmentCode) }, { label: 'Credits', cls: 'num', render: (p) => p.totalCredits },
  ],
  fields: (p, l) => [
    { name: 'code', label: 'Code', required: true, value: p.code }, { name: 'totalCredits', label: 'Total credits', type: 'number', required: true, value: p.totalCredits ?? 160 },
    { name: 'name', label: 'Name', required: true, full: true, value: p.name },
    { name: 'departmentId', label: 'Department', type: 'select', required: true, full: true, value: p.departmentId, options: opts(l.departments) },
  ],
});

const semesters = (ctx) => crudPage(ctx, {
  route: 'admin/semesters', endpoint: '/api/admin/semesters', noun: 'semester',
  columns: [
    { label: 'Semester', render: (s) => `<b>${esc(s.name)}</b> ${s.current ? badge('Current', 'blue') : ''}` },
    { label: 'Dates', render: (s) => `${esc(fmtDate(s.startDate))} – ${esc(fmtDate(s.endDate))}` },
    { label: 'Enrollment window', render: (s) => `${esc(fmtDate(s.enrollmentStart))} – ${esc(fmtDate(s.enrollmentEnd))} ${s.enrollmentOpenNow ? badge('Open', 'green') : badge('Closed')}` },
    { label: 'Courses', cls: 'num', render: (s) => s.courseCount },
  ],
  fields: (s) => [
    { name: 'name', label: 'Name', required: true, full: true, value: s.name, placeholder: 'Spring 2027' },
    { name: 'startDate', label: 'Starts', type: 'date', required: true, value: s.startDate }, { name: 'endDate', label: 'Ends', type: 'date', required: true, value: s.endDate },
    { name: 'enrollmentStart', label: 'Enrollment opens', type: 'date', value: s.enrollmentStart }, { name: 'enrollmentEnd', label: 'Add/drop closes', type: 'date', value: s.enrollmentEnd },
    { name: 'current', label: 'This is the current semester', type: 'checkbox', full: true, value: s.current },
  ],
});

// ---------------------------------------------------------------- courses & routine
const DAY_MAP = { sat: 'SATURDAY', sun: 'SUNDAY', mon: 'MONDAY', tue: 'TUESDAY', wed: 'WEDNESDAY', thu: 'THURSDAY', fri: 'FRIDAY' };
const slotsToText = (slots = []) => slots.map((s) => `${titleCase(s.day).slice(0, 3)} ${s.start}-${s.end} ${s.room || ''}`.trim()).join('\n');
function textToSlots(text) {
  return text.split('\n').map((l) => l.trim()).filter(Boolean).map((line) => {
    const m = line.match(/^(\w{3})\w*\s+(\d{1,2}:\d{2})\s*-\s*(\d{1,2}:\d{2})\s*(.*)$/i);
    if (!m || !DAY_MAP[m[1].toLowerCase()]) throw new Error(`Could not read class time "${line}". Use: Sun 10:00-11:30 Room 402`);
    const pad = (t) => t.padStart(5, '0');
    return { day: DAY_MAP[m[1].toLowerCase()], start: pad(m[2]), end: pad(m[3]), room: m[4] };
  });
}

async function courses(ctx) {
  const lookups = await api.get('/api/lookups');
  const sem = ctx.params.get('semesterId') || lookups.semesters.find((s) => s.current)?.id || '';
  await crudPage(ctx, {
    route: 'admin/courses', endpoint: '/api/admin/courses', listEndpoint: `/api/admin/courses?semesterId=${encodeURIComponent(sem)}`, noun: 'course', wide: true,
    extraActions: `<select class="inline-select" data-sem aria-label="Semester">${lookups.semesters.map((s) => `<option value="${esc(s.id)}" ${s.id === sem ? 'selected' : ''}>${esc(s.name)}</option>`).join('')}</select>`,
    columns: [
      { label: 'Course', render: (c) => `<b>${esc(c.code)}</b><span class="sub">${esc(c.title)}</span>` },
      { label: 'Teacher', render: (c) => esc(c.teacherName) },
      { label: 'Schedule', render: (c) => `${esc(c.scheduleText || '—')}<span class="sub">${esc(c.rooms)}</span>` },
      { label: 'Credits', cls: 'num', render: (c) => num(c.credits, 1) },
      { label: 'Seats', cls: 'num', render: (c) => `${c.enrolledCount}/${c.capacity}` },
      { label: 'Policy', render: (c) => badge(c.policy) },
    ],
    fields: (c, l) => [
      { name: 'code', label: 'Code', required: true, value: c.code, placeholder: 'CSE-101' },
      { name: 'title', label: 'Title', required: true, value: c.title },
      { name: 'credits', label: 'Credits', type: 'number', required: true, step: '0.5', value: c.credits ?? 3 },
      { name: 'capacity', label: 'Capacity', type: 'number', required: true, value: c.capacity ?? 40 },
      { name: 'semesterId', label: 'Semester', type: 'select', required: true, value: c.semesterId || sem, options: l.semesters.map((x) => [x.id, x.name]) },
      { name: 'departmentId', label: 'Department', type: 'select', required: true, value: c.departmentId, options: opts(l.departments) },
      { name: 'teacherId', label: 'Teacher', type: 'select', value: c.teacherId, options: l.teachers.map((t) => [t.id, `${t.name} (${t.code})`]) },
      { name: 'section', label: 'Section', value: c.section || 'A' },
      { name: 'policy', label: 'Enrollment policy', type: 'select', placeholder: false, value: c.policy || 'OPEN', options: l.enrollmentPolicies.map((p) => [p, titleCase(p)]) },
      { name: 'prerequisites', label: 'Prerequisite course codes', value: (c.prerequisites || []).join(', '), placeholder: 'CSE-111, MAT-111' },
      { name: 'slots', label: 'Weekly classes (one per line)', type: 'textarea', full: true, value: slotsToText(c.slots), placeholder: 'Sun 10:00-11:30 Room 402\nTue 10:00-11:30 Room 402', hint: 'Format: Day start-end room. Students are notified if the routine changes.' },
      { name: 'description', label: 'Description', type: 'textarea', full: true, value: c.description },
    ],
    toBody: (v) => ({ ...v, prerequisites: v.prerequisites.split(',').map((x) => x.trim()).filter(Boolean), slots: textToSlots(v.slots) }),
  });
  ctx.actions.querySelector('[data-sem]')?.addEventListener('change', (e) => { window.location.hash = `#/admin/courses?semesterId=${e.target.value}`; });
}

async function routine(ctx) {
  const sec = ctx.params.get('section') || '';
  const d = await api.get('/api/admin/routine' + (sec ? `?section=${encodeURIComponent(sec)}` : ''));
  const secs = d.sections || [];
  if (secs.length) {
    ctx.actions.innerHTML = `<div class="row" style="gap:8px;flex-wrap:wrap">
      <input type="search" list="adm-sec-list" placeholder="Search section (e.g. 72-T)" value="${d.selectedSection === 'ALL' ? '' : esc(d.selectedSection || '')}" style="min-width:210px" data-sec-input>
      <datalist id="adm-sec-list">${secs.map((s) => `<option value="${esc(s)}">`).join('')}</datalist>
      <select aria-label="Section" data-sec>${secs.map((s) => `<option value="${esc(s)}" ${s === d.selectedSection ? 'selected' : ''}>Section ${esc(s)}</option>`).join('')}<option value="ALL" ${d.selectedSection === 'ALL' ? 'selected' : ''}>All sections</option></select>
    </div>`;
    const go = (val) => { window.location.hash = `#/admin/routine?section=${encodeURIComponent(val)}`; };
    ctx.actions.querySelector('[data-sec]').addEventListener('change', (e) => go(e.target.value));
    const inp = ctx.actions.querySelector('[data-sec-input]');
    inp.addEventListener('change', (e) => { if (e.target.value.trim()) go(e.target.value.trim()); });
    inp.addEventListener('keydown', (e) => { if (e.key === 'Enter' && inp.value.trim()) { e.preventDefault(); go(inp.value.trim()); } });
  }
  ctx.body.innerHTML = `${d.clashes.length ? `<div class="alert warn"><b>Room clashes found:</b><ul>${d.clashes.map((c) => `<li>${esc(c.room)} on ${esc(titleCase(c.day))}: ${esc(c.courses)}</li>`).join('')}</ul></div>` : '<div class="alert info">No room clashes in the current semester.</div>'}
  ${routineGrid(d.rows)}<p class="muted" style="margin-top:12px">Edit class times from Courses.</p>`;
}

// ---------------------------------------------------------------- enrollments
async function enrollments(ctx) {
  const status = ctx.params.get('status') ?? 'PENDING_APPROVAL';
  const [list, lookups] = await Promise.all([api.get(`/api/admin/enrollments?status=${status}`), api.get('/api/lookups')]);
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} Enroll a student</button>`;
  ctx.body.innerHTML = tabs([['PENDING_APPROVAL', 'Waiting for approval'], ['ENROLLED', 'Enrolled'], ['REJECTED', 'Rejected'], ['DROPPED', 'Dropped'], ['COMPLETED', 'Completed'], ['', 'All']], status)
    + panel('', table([
      { label: 'Student', render: (e) => `<b>${esc(e.studentName)}</b><span class="sub">${esc(e.studentCode)}</span>` },
      { label: 'Course', render: (e) => `<b>${esc(e.courseCode)}</b><span class="sub">${esc(e.courseTitle)}</span>` },
      { label: 'Semester', render: (e) => esc(e.semesterName) },
      { label: 'Status', render: (e) => badge(e.status) },
      { label: 'Requested', render: (e) => esc(fmtDate(e.createdAt)) },
      { label: '', render: (e) => `<div class="row" style="justify-content:flex-end;flex-wrap:nowrap">${e.status === 'PENDING_APPROVAL' ? `<button class="btn btn-sm btn-primary" data-approve="${esc(e.id)}">Approve</button><button class="btn btn-sm" data-reject="${esc(e.id)}">Reject</button>` : ''}<button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(e.id)}" aria-label="Remove">${icon('trash')}</button></div>` },
    ], list, 'No enrollments in this list'), '', true);
  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/admin/enrollments?status=${b.dataset.tab}`; }));
  ctx.body.querySelectorAll('[data-approve]').forEach((b) => b.addEventListener('click', async () => { if (await act(b, () => api.post(`/api/admin/enrollments/${b.dataset.approve}/approve`, {}))) ctx.reload(); }));
  ctx.body.querySelectorAll('[data-reject]').forEach((b) => b.addEventListener('click', () => formModal({
    title: 'Reject enrollment', submitLabel: 'Reject', fields: [{ name: 'note', label: 'Reason (sent to the student)', type: 'textarea', full: true }],
    onSubmit: async (v) => { await api.post(`/api/admin/enrollments/${b.dataset.reject}/reject`, v); toast('Enrollment rejected'); ctx.reload(); },
  })));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Remove this enrollment record completely?', 'Remove'))) return;
    if (await act(b, () => api.del(`/api/admin/enrollments/${b.dataset.del}`))) ctx.reload();
  }));
  ctx.actions.querySelector('[data-new]').addEventListener('click', async () => {
    const [studs, crs] = await Promise.all([api.get('/api/admin/students'), api.get(`/api/admin/courses?semesterId=${lookups.semesters.find((s) => s.current)?.id || ''}`)]);
    formModal({
      title: 'Enroll a student', submitLabel: 'Enroll', intro: 'Skips the enrollment window and approval, but still checks capacity, prerequisites, credit limit and clashes.',
      fields: [
        { name: 'studentId', label: 'Student', type: 'select', required: true, full: true, options: studs.map((s) => [s.id, `${s.studentId} – ${s.fullName}`]) },
        { name: 'courseId', label: 'Course', type: 'select', required: true, full: true, options: crs.map((c) => [c.id, `${c.code} – ${c.title}`]) },
      ],
      onSubmit: async (v) => { await api.post('/api/admin/enrollments', v); toast('Student enrolled'); ctx.reload(); },
    });
  });
}

// ---------------------------------------------------------------- assessment
async function examinations(ctx) {
  const lookups = await api.get('/api/lookups');
  const courses = await api.get(`/api/admin/courses?semesterId=${lookups.semesters.find((s) => s.current)?.id || ''}`);
  await examManager(ctx, '/api/admin/examinations', courses);
}

async function assignments(ctx) {
  const list = await api.get('/api/admin/assignments');
  ctx.body.innerHTML = panel('', table([
    { label: 'Assignment', render: (a) => `<b>${esc(a.title)}</b><span class="sub">${esc(a.courseCode)} ${esc(a.courseTitle)}</span>` },
    { label: 'Deadline', render: (a) => esc(fmtDateTime(a.deadline)) },
    { label: 'Submitted', cls: 'num', render: (a) => `${a.submittedCount}/${a.studentCount}` },
    { label: '', render: (a) => `<button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(a.id)}" aria-label="Delete">${icon('trash')}</button>` },
  ], list, 'No assignments'), '<span class="muted">Teachers create assignments from their panel.</span>', true);
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Delete this assignment?', 'Delete'))) return;
    if (await act(b, () => api.del(`/api/admin/assignments/${b.dataset.del}`))) ctx.reload();
  }));
}

async function marks(ctx) {
  const tab = ctx.params.get('tab') || 'SUBMITTED';
  ctx.body.innerHTML = tabs([['SUBMITTED', 'Waiting for approval'], ['APPROVED', 'Approved, not published'], ['PUBLISHED', 'Published'], ['DRAFT', 'Teacher drafts'], ['results', 'Final results']], tab) + '<div data-inner></div>';
  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/admin/marks?tab=${b.dataset.tab}`; }));
  const inner = ctx.body.querySelector('[data-inner]');
  if (tab === 'results') return finalResults(ctx, inner);
  const groups = await api.get(`/api/admin/marks?status=${tab}`);
  inner.innerHTML = panel('', table([
    { label: 'Course', render: (g) => `<b>${esc(g.courseCode)}</b><span class="sub">${esc(g.courseTitle)}</span>` },
    { label: 'Assessment', render: (g) => `${esc(g.title)}<span class="sub">${esc(titleCase(g.component))}, out of ${num(g.total, 1)}</span>` },
    { label: 'Average', cls: 'num', render: (g) => num(g.average, 1) },
    { label: 'Students', cls: 'num', render: (g) => g.count },
    { label: 'Teacher', render: (g) => esc(g.enteredBy) },
    { label: '', render: (g, i) => `<div class="row" style="justify-content:flex-end;flex-wrap:nowrap"><button class="btn btn-sm" data-view="${groups.indexOf(g)}">View</button>
      ${tab === 'SUBMITTED' ? `<button class="btn btn-sm btn-primary" data-do="approve" data-i="${groups.indexOf(g)}">Approve</button><button class="btn btn-sm" data-do="return" data-i="${groups.indexOf(g)}">Return</button>` : ''}
      ${tab === 'APPROVED' ? `<button class="btn btn-sm btn-primary" data-do="publish" data-i="${groups.indexOf(g)}">Publish</button>` : ''}</div>` },
  ], groups, 'Nothing in this list'), '', true);
  inner.querySelectorAll('[data-view]').forEach((b) => b.addEventListener('click', () => {
    const g = groups[b.dataset.view];
    modal({ title: `${g.courseCode} ${g.title}`, body: table([{ label: 'Student', render: (e) => `${esc(e.name)}<span class="sub">${esc(e.studentCode)}</span>` }, { label: 'Marks', cls: 'num', render: (e) => `${num(e.obtained, 1)} / ${num(g.total, 1)}` }], g.entries) });
  }));
  inner.querySelectorAll('[data-do]').forEach((b) => b.addEventListener('click', async () => {
    const g = groups[b.dataset.i];
    const body = { courseId: g.courseId, component: g.component, title: g.title };
    if (b.dataset.do === 'publish' && !(await confirmDialog(`Publish ${g.courseCode} ${g.title} to ${g.count} students?`, 'Publish', false))) return;
    if (await act(b, () => api.post(`/api/admin/marks/${b.dataset.do}`, body))) ctx.reload();
  }));
}

async function finalResults(ctx, inner) {
  const lookups = await api.get('/api/lookups');
  const courses = await api.get(`/api/admin/courses?semesterId=${lookups.semesters.find((s) => s.current)?.id || ''}`);
  const id = ctx.params.get('courseId') || courses[0]?.id;
  inner.innerHTML = `<div class="alert info">Final grades are calculated from approved and published marks using the UGC grading scale. Publishing creates official results, adds them to each student's CGPA and marks the course as completed.</div>
  <div class="row" style="margin-bottom:14px"><select class="inline-select" data-c aria-label="Course">${courses.map((c) => `<option value="${esc(c.id)}" ${c.id === id ? 'selected' : ''}>${esc(c.code)} – ${esc(c.title)}</option>`).join('')}</select>
  <button class="btn btn-primary" data-publish>Publish final results</button></div><div data-preview>${'<div class="loading"><span class="spinner"></span></div>'}</div>`;
  inner.querySelector('[data-c]').addEventListener('change', (e) => { window.location.hash = `#/admin/marks?tab=results&courseId=${e.target.value}`; });
  if (!id) { inner.querySelector('[data-preview]').innerHTML = empty('No courses'); return; }
  const rows = await api.get(`/api/admin/results/preview?courseId=${id}`);
  inner.querySelector('[data-preview]').innerHTML = panel('Preview', table([
    { label: 'Student', render: (r) => `${esc(r.name)}<span class="sub">${esc(r.code)}</span>` },
    { label: 'Assessments', cls: 'num', render: (r) => r.assessments },
    { label: 'Marks', cls: 'num', render: (r) => `${num(r.obtained, 1)} / ${num(r.total, 1)}` },
    { label: '%', cls: 'num', render: (r) => num(r.percent, 1) },
    { label: 'Grade', render: (r) => `<b>${esc(r.grade)}</b> (${num(r.point)})` },
  ], rows, 'No enrolled students'), '', true);
  inner.querySelector('[data-publish]').addEventListener('click', async (e) => {
    if (!(await confirmDialog('Publish final results for this course? Students will see their grades immediately.', 'Publish', false))) return;
    if (await act(e.target, () => api.post('/api/admin/results/publish', { courseId: id }))) ctx.reload();
  });
}

// ---------------------------------------------------------------- communication & system
async function announcements(ctx) {
  const [list, lookups, courses] = await Promise.all([api.get('/api/admin/announcements'), api.get('/api/lookups'), api.get('/api/admin/courses')]);
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} New announcement</button>`;
  ctx.body.innerHTML = panel('', announcementList(list, true), '', true);
  bindAnnouncementDelete(ctx.body, '/api/admin/announcements', ctx.reload);
  const targets = {
    DEPARTMENT: lookups.departments.map((d) => [d.id, `${d.code} – ${d.name}`]),
    PROGRAM: lookups.programs.map((p) => [p.id, p.name]),
    SEMESTER: lookups.semesters.map((s) => [s.id, s.name]),
    COURSE: courses.map((c) => [c.id, `${c.code} – ${c.title}`]),
  };
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => {
    const m = formModal({
      title: 'New announcement', submitLabel: 'Publish',
      fields: [
        { name: 'scope', label: 'Audience', type: 'select', placeholder: false, value: 'UNIVERSITY', options: lookups.announcementScopes.map((s) => [s, titleCase(s)]) },
        { name: 'targetId', label: 'Target', hint: 'Batch: e.g. 2023. Section: batch:section, e.g. 2023:A', placeholder: 'Not needed for university-wide' },
        { name: 'title', label: 'Title', required: true, full: true },
        { name: 'body', label: 'Message', type: 'textarea', required: true, full: true },
        { name: 'important', label: 'Important', type: 'checkbox' }, { name: 'pinned', label: 'Pin to top', type: 'checkbox' },
      ],
      onSubmit: async (v) => { await api.post('/api/admin/announcements', v); toast('Announcement published'); ctx.reload(); },
    });
    const scope = m.querySelector('[name=scope]');
    const swap = () => {
      const holder = m.querySelector('[name=targetId]').closest('.field');
      const t = targets[scope.value];
      holder.innerHTML = t ? `<label for="f-targetId">Target *</label><select id="f-targetId" name="targetId">${t.map(([v, l]) => `<option value="${esc(v)}">${esc(l)}</option>`).join('')}</select>`
        : `<label for="f-targetId">Target</label><input id="f-targetId" name="targetId" placeholder="${scope.value === 'UNIVERSITY' ? 'Not needed for university-wide' : scope.value === 'SECTION' ? '2023:A' : '2023'}" ${scope.value === 'UNIVERSITY' ? 'disabled' : ''}>`;
    };
    scope.addEventListener('change', swap);
    swap();
  });
}

async function automation(ctx) {
  const s = await api.get('/api/admin/automation');
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-run>${icon('zap')} Run for all students now</button>`;
  ctx.body.innerHTML = `<div class="alert info">Auto-pilot is plain Java logic that works without an AI key. It runs every hour, whenever a student signs in, and when you press the button. It never creates the same reminder twice.</div>
  <div class="grid grid-main"><div class="stack">${panel('Rules', `<ul class="list">${s.rules.map((r) => `<li class="list-item"><div class="grow"><b>${esc(r.name)}</b><div class="muted">${esc(r.description)}</div></div>${s.enabled ? badge('On', 'green') : badge('Off')}</li>`).join('')}</ul>`, '', true)}</div>
  <div class="stack">${panel('Last run', s.lastRun ? `<p><b>${s.lastRun.created}</b> item(s) created for ${s.lastRun.students} students</p><p class="muted">${esc(fmtDateTime(s.lastRun.at))} by ${esc(s.lastRun.triggeredBy)}</p>` : '<p class="muted">Not run yet since the server started.</p>')}
  ${panel('Settings', `<p class="muted">Turn auto-pilot on or off and change how many days ahead it looks in Settings.</p><a class="btn" href="#/admin/settings">Open settings</a>`)}</div></div>`;
  ctx.actions.querySelector('[data-run]').addEventListener('click', async (e) => { if (await act(e.target, () => api.post('/api/admin/automation/run'))) ctx.reload(); });
}

async function dataPage(ctx) {
  ctx.body.innerHTML = `<div class="grid grid-2">
    ${panel('Export to CSV', `<p class="muted">Download data to open in Excel or Google Sheets.</p><div class="row">${['students', 'teachers', 'courses', 'results'].map((e) => `<button class="btn" data-export="${e}">${icon('download')} ${titleCase(e)}</button>`).join('')}</div>`)}
    ${panel('Backup', `<p class="muted">Copies every JSON data file into the backups folder. Backups are also made automatically before changes.</p><button class="btn" data-backup>${icon('shield')} Back up now</button>`)}
  </div><div style="margin-top:16px">${panel('Import students from CSV', `<p class="muted">Columns: <code>studentId,fullName,username,email,password,departmentCode,batch,section</code>. Every row is checked first. If any row has a problem, nothing is imported.</p>
    <div class="row" style="margin-bottom:10px"><input type="file" accept=".csv,text/csv" data-file style="max-width:320px"><button class="btn btn-sm btn-ghost" data-sample>Insert sample</button></div>
    <textarea data-csv rows="7" placeholder="studentId,fullName,username,email,password,departmentCode,batch,section"></textarea>
    <div data-result style="margin-top:10px"></div>
    <div class="row"><button class="btn" data-validate>Check file</button><button class="btn btn-primary" data-import>Import students</button></div>`)}</div>`;
  ctx.body.querySelectorAll('[data-export]').forEach((b) => b.addEventListener('click', () => api.download(`/api/admin/export/${b.dataset.export}`).catch(toastError)));
  ctx.body.querySelector('[data-backup]').addEventListener('click', (e) => act(e.target, () => api.post('/api/admin/backup')));
  const csv = ctx.body.querySelector('[data-csv]');
  const out = ctx.body.querySelector('[data-result]');
  ctx.body.querySelector('[data-file]').addEventListener('change', async (e) => { const f = e.target.files[0]; if (f) csv.value = await f.text(); });
  ctx.body.querySelector('[data-sample]').addEventListener('click', () => { csv.value = 'studentId,fullName,username,email,password,departmentCode,batch,section\n2024-1-60-050,Arif Rahman,arif,arif@student.campusmate.edu,welcome1,CSE,2024,A\n2024-1-60-051,Mim Akter,mim,mim@student.campusmate.edu,welcome1,CSE,2024,A'; });
  const run = async (btn, dryRun) => {
    out.innerHTML = '';
    btn.disabled = true;
    try {
      const r = await api.post('/api/admin/import/students', { csv: csv.value, dryRun });
      out.innerHTML = `<div class="alert info">${esc(r.message)}</div>`;
    } catch (err) { out.innerHTML = errorBox(err); } finally { btn.disabled = false; }
  };
  ctx.body.querySelector('[data-validate]').addEventListener('click', (e) => run(e.target, true));
  ctx.body.querySelector('[data-import]').addEventListener('click', (e) => run(e.target, false));
}

async function roles(ctx) {
  const list = await api.get('/api/admin/roles');
  ctx.body.innerHTML = `<div class="alert info">Every API endpoint checks the signed-in user's role on the server. The menu only hides what a role cannot use.</div>
  <div class="grid grid-3">${list.map((r) => panel(r.label, `<p class="muted">${r.users} user(s)</p><ul style="padding-left:18px;margin:0">${r.permissions.map((p) => `<li><code>${esc(p)}</code></li>`).join('')}</ul>`)).join('')}</div>`;
}

async function audit(ctx) {
  const q = ctx.params.get('q') || '';
  const list = await api.get(`/api/admin/audit-logs?q=${encodeURIComponent(q)}`);
  ctx.body.innerHTML = `<form class="row" data-s style="margin-bottom:14px"><input name="q" value="${esc(q)}" placeholder="Filter by action, person or details" style="max-width:340px"><button class="btn">Filter</button></form>
  ${panel('', table([
    { label: 'When', render: (l) => `${esc(fmtDateTime(l.createdAt))}` },
    { label: 'Who', render: (l) => esc(l.actorName) },
    { label: 'Action', render: (l) => `<b>${esc(titleCase(l.action))}</b>` },
    { label: 'Details', render: (l) => `${esc(l.details || '')}<span class="sub">${esc(l.entityType || '')} ${esc(l.entityId || '')}</span>` },
  ], list, 'No matching entries'), '', true)}`;
  ctx.body.querySelector('[data-s]').addEventListener('submit', (e) => { e.preventDefault(); window.location.hash = `#/admin/audit?q=${encodeURIComponent(e.target.q.value)}`; });
}

async function feedback(ctx) {
  const list = await api.get('/api/admin/teacher-evaluations');
  ctx.body.innerHTML = list.length ? `<div class="grid grid-2">${list.map((t) => panel(t.teacherName, `<p><b style="font-size:1.4rem">${num(t.average, 1)}</b> / 5 from ${t.count} student(s)</p>${t.comments.length ? `<ul style="padding-left:18px">${t.comments.map((c) => `<li>${esc(c)}</li>`).join('')}</ul>` : '<p class="muted">No comments</p>'}`)).join('')}</div>`
    : empty('No feedback yet', 'Students can rate their teachers from the Teacher feedback page.', 'star');
}

async function settings(ctx) {
  const s = await api.get('/api/admin/settings');
  const fields = [
    ['universityName', 'University name', 'text'], ['maxCredits', 'Maximum credits per semester', 'number'],
    ['minAttendancePercent', 'Minimum attendance (%)', 'number'], ['examReminderDays', 'Exam reminders: days ahead', 'number'],
    ['assignmentReminderDays', 'Assignment reminders: days ahead', 'number'], ['aiDailyLimit', 'AI messages per user per day', 'number'],
    ['aiPerMinuteLimit', 'AI messages per user per minute', 'number'],
  ];
  ctx.body.innerHTML = panel('', `<form class="form-grid" data-f>${fields.map(([n, l, t]) => `<div class="field"><label for="s-${n}">${l}</label><input id="s-${n}" name="${n}" type="${t}" value="${esc(s[n])}"></div>`).join('')}
    <div class="field full"><label class="check"><input type="checkbox" name="automationEnabled" ${s.automationEnabled ? 'checked' : ''}> Auto-pilot enabled</label></div>
    <div class="full" data-err></div><div class="full"><button class="btn btn-primary">Save settings</button></div></form>`);
  ctx.body.querySelector('[data-f]').addEventListener('submit', async (e) => {
    e.preventDefault();
    const body = {};
    e.target.querySelectorAll('input').forEach((i) => { body[i.name] = i.type === 'checkbox' ? i.checked : i.value; });
    try { await api.put('/api/admin/settings', body); toast('Settings saved'); ctx.body.querySelector('[data-err]').innerHTML = ''; } catch (err) { ctx.body.querySelector('[data-err]').innerHTML = errorBox(err); }
  });
}

export const adminRoutes = {
  'admin/dashboard': { title: 'Overview', roles: R, render: dashboard },
  'admin/students': { title: 'Students', roles: R, crumbs: ['People'], render: students },
  'admin/teachers': { title: 'Teachers', roles: R, crumbs: ['People'], render: teachers },
  'admin/departments': { title: 'Departments', roles: R, crumbs: ['Academic'], render: departments },
  'admin/programs': { title: 'Programs', roles: R, crumbs: ['Academic'], render: programs },
  'admin/semesters': { title: 'Semesters', roles: R, crumbs: ['Academic'], subtitle: 'Exactly one semester is current. Its enrollment window controls add/drop.', render: semesters },
  'admin/courses': { title: 'Courses', roles: R, crumbs: ['Academic'], render: courses },
  'admin/routine': { title: 'Class routine', roles: R, crumbs: ['Academic'], render: routine },
  'admin/enrollments': { title: 'Enrollments', roles: R, crumbs: ['Academic'], render: enrollments },
  'admin/examinations': { title: 'Examinations', roles: R, crumbs: ['Assessment'], render: examinations },
  'admin/assignments': { title: 'Assignments', roles: R, crumbs: ['Assessment'], render: assignments },
  'admin/marks': { title: 'Marks & results', roles: R, crumbs: ['Assessment'], subtitle: 'Approve submitted marks, publish them, and publish final grades.', render: marks },
  'admin/announcements': { title: 'Announcements', roles: R, render: announcements },
  'admin/automation': { title: 'Auto-pilot', roles: R, crumbs: ['System'], render: automation },
  'admin/data': { title: 'Import & export', roles: R, crumbs: ['System'], render: dataPage },
  'admin/roles': { title: 'Roles & permissions', roles: R, crumbs: ['System'], render: roles },
  'admin/audit': { title: 'Audit log', roles: R, crumbs: ['System'], render: audit },
  'admin/feedback': { title: 'Teacher feedback', roles: R, crumbs: ['System'], render: feedback },
  'admin/settings': { title: 'Settings', roles: R, crumbs: ['System'], render: settings },
};
