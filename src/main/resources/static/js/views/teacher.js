// Teacher pages. The server only returns data of the teacher's own courses.
import { api } from '../api.js';
import {
  esc, icon, badge, bar, stat, empty, table, panel, fmtDate, fmtDateTime, fmtTime, inDays, num, titleCase,
  formModal, modal, confirmDialog, toast, toastError, act, toLocalInput, errorBox,
} from '../components.js';
import { aiStrip, bindAiStrip, routineGrid, todayTimeline, announcementList, bindAnnouncementDelete } from './common.js';

const R = ['TEACHER'];

/** A course <select> that reloads the page with ?courseId=. Returns the chosen course id. */
async function coursePicker(ctx, route) {
  const courses = await api.get('/api/teacher/courses');
  const id = ctx.params.get('courseId') || courses[0]?.id || '';
  ctx.actions.insertAdjacentHTML('afterbegin', `<select class="inline-select" data-course aria-label="Course">${courses.map((c) => `<option value="${esc(c.id)}" ${c.id === id ? 'selected' : ''}>${esc(c.code)} – ${esc(c.title)}</option>`).join('')}</select>`);
  ctx.actions.querySelector('[data-course]').addEventListener('change', (e) => { window.location.hash = `#/${route}?courseId=${e.target.value}`; });
  return { courses, id, course: courses.find((c) => c.id === id) };
}

const courseOptions = (courses) => courses.map((c) => [c.id, `${c.code} – ${c.title}`]);

// ---------------------------------------------------------------- dashboard
async function dashboard(ctx) {
  const d = await api.get('/api/teacher/dashboard');
  const s = d.stats;
  ctx.body.innerHTML = `
  ${aiStrip(['Which students have low attendance?', 'Draft an announcement about next week\'s quiz', 'Schedule a quiz for CSE-221', 'Summarize my week'],
    'Ask CampusMate AI to check, draft or schedule something for your courses…')}
  <div class="stats">${stat('Courses', s.courses)}${stat('Students', s.students)}${stat('Upcoming exams', s.upcomingExams)}${stat('Low attendance', s.lowAttendance, 'students below minimum', s.lowAttendance > 0)}</div>
  <section class="panel today" style="margin-bottom:16px"><div class="spread"><h2>Today's classes</h2><a class="btn btn-sm" href="#/teacher/attendance">Take attendance</a></div>${todayTimeline(d.todayClasses)}</section>
  <div class="grid grid-main"><div class="stack">
    ${panel('My courses', table([
      { label: 'Course', render: (c) => `<b>${esc(c.code)}</b><span class="sub">${esc(c.title)}</span>` },
      { label: 'Schedule', render: (c) => `${esc(c.scheduleText)}<span class="sub">${esc(c.rooms)}</span>` },
      { label: 'Students', cls: 'num', render: (c) => c.enrolledCount },
    ], d.courses), '<a class="btn btn-sm btn-ghost" href="#/teacher/courses">Details</a>', true)}
    ${panel('Upcoming exams', d.upcomingExams.length ? `<ul class="list">${d.upcomingExams.map((e) => `<li class="list-item"><div class="grow"><b>${esc(e.title)}</b><div class="muted">${esc(fmtDate(e.date))}, ${esc(fmtTime(e.startTime))} – ${esc(e.venue)}</div></div><span class="muted">${esc(inDays(e.daysLeft))}</span></li>`).join('')}</ul>` : empty('No upcoming exams'), '<a class="btn btn-sm btn-ghost" href="#/teacher/examinations">Manage</a>', true)}
    ${panel('Open assignments', d.assignments.length ? `<ul class="list">${d.assignments.map((a) => `<li class="list-item"><div class="grow"><b>${esc(a.title)}</b><div class="muted">${esc(a.courseCode)} – due ${esc(fmtDateTime(a.deadline))}</div></div><span class="muted">${a.submittedCount}/${a.studentCount} submitted</span></li>`).join('')}</ul>` : empty('No open assignments'), '<a class="btn btn-sm btn-ghost" href="#/teacher/assignments">Manage</a>', true)}
  </div><div class="stack">
    ${panel('Students below minimum attendance', d.lowAttendance.length ? `<ul class="list">${d.lowAttendance.map((x) => `<li class="list-item"><div class="grow"><b>${esc(x.name)}</b><div class="muted">${esc(x.studentCode)} – ${esc(x.courseCode)}</div></div><b style="color:#DC2626">${num(x.percent, 1)}%</b></li>`).join('')}</ul>` : empty('Everyone is above the minimum', '', 'checkCircle'), '', true)}
    ${s.draftAssessments ? `<div class="alert warn">You have ${s.draftAssessments} draft assessment(s) not yet submitted for approval. <a href="#/teacher/marks">Review marks</a></div>` : ''}
    ${panel('Announcements', announcementList(d.announcements), '', true)}
  </div></div>`;
  bindAiStrip(ctx.body);
}

// ---------------------------------------------------------------- courses / routine
async function courses(ctx) {
  const list = await api.get('/api/teacher/courses');
  ctx.body.innerHTML = list.length ? `<div class="course-grid">${list.map((c) => `<article class="panel course-card">
    <span class="course-code">${esc(c.code)}</span><h3>${esc(c.title)}</h3>
    <div class="course-meta"><span>${esc(c.scheduleText)}</span><span>${esc(c.rooms)}</span><span>${num(c.credits, 1)} credits – section ${esc(c.section)} – ${c.enrolledCount} students</span></div>
    <div class="foot"><button class="btn btn-sm" data-students="${esc(c.id)}">${icon('users')} Students</button><a class="btn btn-sm" href="#/teacher/attendance?courseId=${esc(c.id)}">Attendance</a></div></article>`).join('')}</div>`
    : empty('No courses assigned', 'Ask the administrator to assign you to courses.', 'book');
  ctx.body.querySelectorAll('[data-students]').forEach((b) => b.addEventListener('click', async () => {
    const c = list.find((x) => x.id === b.dataset.students);
    const students = await api.get(`/api/teacher/courses/${c.id}/students`);
    modal({ title: `${c.code} students (${students.length})`, wide: true, body: table([
      { label: 'Student ID', render: (s) => esc(s.studentId) }, { label: 'Name', render: (s) => esc(s.fullName) },
      { label: 'Email', render: (s) => `<a href="mailto:${esc(s.email)}">${esc(s.email)}</a>` }, { label: 'Batch', render: (s) => `${esc(s.batch || '')} ${esc(s.section || '')}` },
    ], students) });
  }));
}

async function routine(ctx) { ctx.body.innerHTML = routineGrid(await api.get('/api/teacher/routine')); }

// ---------------------------------------------------------------- attendance
async function attendance(ctx) {
  const { id } = await coursePicker(ctx, 'teacher/attendance');
  if (!id) { ctx.body.innerHTML = empty('No courses assigned'); return; }
  const report = await api.get(`/api/teacher/attendance?courseId=${id}`);
  const today = new Date().toISOString().slice(0, 10);
  const editDate = ctx.params.get('date') || today;
  const existing = report.sessions.find((s) => s.date === editDate);
  const marks = {};
  report.students.forEach((s) => { marks[s.studentId] = existing?.records?.[s.studentId] || 'PRESENT'; });
  const seg = (sid) => `<div class="seg" role="group" aria-label="Status">${['PRESENT', 'LATE', 'ABSENT', 'EXCUSED'].map((v) => `<button type="button" data-sid="${esc(sid)}" data-v="${v}" class="${marks[sid] === v ? 'on' : ''}">${titleCase(v)}</button>`).join('')}</div>`;

  ctx.body.innerHTML = `<div class="grid grid-main"><div class="stack">
    <section class="panel"><div class="panel-head"><h2>${existing ? 'Edit attendance' : 'Take attendance'}</h2><button class="btn btn-sm" data-all>Mark everyone present</button></div>
      <div class="panel-body" style="padding-bottom:0"><div class="row"><div style="width:180px"><label for="att-date">Date</label><input type="date" id="att-date" value="${esc(editDate)}" max="${today}"></div>
      <div style="flex:1;min-width:200px"><label for="att-topic">Topic</label><input id="att-topic" value="${esc(existing?.topic || '')}" placeholder="What did you cover?"></div></div></div>
      <div style="margin-top:14px">${report.students.length ? report.students.map((s) => `<div class="att-row"><div style="flex:1;min-width:180px"><b>${esc(s.name)}</b><div class="muted">${esc(s.code)} – ${num(s.percent, 1)}% so far</div></div>${seg(s.studentId)}</div>`).join('') : empty('No students enrolled')}</div>
      <div class="modal-foot"><span class="muted" style="margin-right:auto" data-summary></span><button class="btn btn-primary" data-save>Save attendance</button></div></section>
  </div><div class="stack">
    ${panel('Attendance so far', table([
      { label: 'Student', render: (s) => `${esc(s.name)}<span class="sub">${esc(s.code)}</span>` },
      { label: '%', cls: 'num', render: (s) => `<b style="${s.belowMinimum ? 'color:#DC2626' : ''}">${num(s.percent, 1)}</b>` },
    ], report.students), '', true)}
    ${panel('Past classes', report.sessions.length ? `<ul class="list">${report.sessions.map((s) => `<li class="list-item"><div class="grow"><b>${esc(fmtDate(s.date))}</b><div class="muted">${esc(s.topic || 'No topic')}</div></div><span class="muted">${s.present}/${s.total}</span><a class="btn btn-sm" href="#/teacher/attendance?courseId=${esc(id)}&date=${esc(s.date)}">Edit</a></li>`).join('')}</ul>` : empty('No classes recorded'), '', true)}
  </div></div>`;
  const summary = () => {
    const v = Object.values(marks);
    ctx.body.querySelector('[data-summary]').textContent = `${v.filter((x) => x === 'PRESENT' || x === 'LATE').length} of ${v.length} present`;
  };
  summary();
  ctx.body.addEventListener('click', (e) => {
    const b = e.target.closest('.seg button');
    if (!b) return;
    marks[b.dataset.sid] = b.dataset.v;
    b.parentElement.querySelectorAll('button').forEach((x) => x.classList.toggle('on', x === b));
    summary();
  });
  ctx.body.querySelector('#att-date').addEventListener('change', (e) => { window.location.hash = `#/teacher/attendance?courseId=${id}&date=${e.target.value}`; });
  ctx.body.querySelector('[data-all]').addEventListener('click', () => {
    Object.keys(marks).forEach((k) => { marks[k] = 'PRESENT'; });
    ctx.body.querySelectorAll('.seg button').forEach((x) => x.classList.toggle('on', x.dataset.v === 'PRESENT'));
    summary();
  });
  ctx.body.querySelector('[data-save]').addEventListener('click', async (e) => {
    const body = { courseId: id, date: ctx.body.querySelector('#att-date').value, topic: ctx.body.querySelector('#att-topic').value, records: marks };
    if (await act(e.target, () => api.post('/api/teacher/attendance', body))) ctx.reload();
  });
}

// ---------------------------------------------------------------- assignments
async function assignments(ctx) {
  const [list, courses] = await Promise.all([api.get('/api/teacher/assignments'), api.get('/api/teacher/courses')]);
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} New assignment</button>`;
  ctx.body.innerHTML = panel('', table([
    { label: 'Assignment', render: (a) => `<b>${esc(a.title)}</b><span class="sub">${esc(a.courseCode)}</span>` },
    { label: 'Deadline', render: (a) => `${esc(fmtDateTime(a.deadline))}${a.overdue ? ` ${badge('Closed', '')}` : ''}` },
    { label: 'Marks', cls: 'num', render: (a) => num(a.totalMarks, 1) },
    { label: 'Submitted', cls: 'num', render: (a) => `${a.submittedCount}/${a.studentCount}` },
    { label: '', render: (a) => `<div class="row" style="justify-content:flex-end"><button class="btn btn-sm" data-subs="${esc(a.id)}">Submissions</button><button class="btn btn-sm btn-ghost" data-edit="${esc(a.id)}" aria-label="Edit">${icon('edit')}</button><button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(a.id)}" aria-label="Delete">${icon('trash')}</button></div>` },
  ], list, 'No assignments yet'), '', true);
  const open = (a = {}) => formModal({
    title: a.id ? 'Edit assignment' : 'New assignment', submitLabel: a.id ? 'Save changes' : 'Publish assignment',
    intro: a.id ? '' : 'Enrolled students are notified as soon as you publish.',
    fields: [
      { name: 'courseId', label: 'Course', type: 'select', required: true, full: true, value: a.courseId, options: courseOptions(courses) },
      { name: 'title', label: 'Title', required: true, full: true, value: a.title },
      { name: 'description', label: 'Instructions', type: 'textarea', full: true, value: a.description },
      { name: 'deadline', label: 'Deadline', type: 'datetime-local', required: true, value: toLocalInput(a.deadline) },
      { name: 'totalMarks', label: 'Total marks', type: 'number', required: true, value: a.totalMarks ?? 10, min: 0 },
      { name: 'attachmentUrl', label: 'Attachment link (optional)', type: 'url', full: true, value: a.attachmentUrl, placeholder: 'https://' },
    ],
    onSubmit: async (v) => {
      if (a.id) await api.put(`/api/teacher/assignments/${a.id}`, v); else await api.post('/api/teacher/assignments', v);
      toast(a.id ? 'Assignment updated' : 'Assignment published');
      ctx.reload();
    },
  });
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => open());
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => open(list.find((x) => x.id === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Delete this assignment and all student progress for it?', 'Delete'))) return;
    if (await act(b, () => api.del(`/api/teacher/assignments/${b.dataset.del}`))) ctx.reload();
  }));
  ctx.body.querySelectorAll('[data-subs]').forEach((b) => b.addEventListener('click', async () => {
    const a = list.find((x) => x.id === b.dataset.subs);
    const subs = await api.get(`/api/teacher/assignments/${a.id}/submissions`);
    modal({ title: `Submissions: ${a.title}`, wide: true, body: table([
      { label: 'Student', render: (s) => `${esc(s.name)}<span class="sub">${esc(s.studentCode)}</span>` },
      { label: 'Status', render: (s) => badge(s.status) + (s.late ? ` ${badge('Late', 'red')}` : '') },
      { label: 'Submission', render: (s) => (s.submissionText ? (/^https?:\/\//.test(s.submissionText) ? `<a href="${esc(s.submissionText)}" target="_blank" rel="noopener">${esc(s.submissionText)}</a>` : esc(s.submissionText)) : '—') },
      { label: 'When', render: (s) => (s.submittedAt ? esc(fmtDateTime(s.submittedAt)) : '—') },
    ], subs) });
  }));
}

// ---------------------------------------------------------------- examinations
export async function examManager(ctx, base, courses) {
  const list = await api.get(base);
  const lookups = await api.get('/api/lookups');
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} Schedule exam</button>`;
  ctx.body.innerHTML = panel('', table([
    { label: 'Exam', render: (e) => `<b>${esc(e.title)}</b><span class="sub">${esc(e.courseCode)}</span>` },
    { label: 'Type', render: (e) => badge(e.type) },
    { label: 'When', render: (e) => `${esc(fmtDate(e.date))}<span class="sub">${esc(fmtTime(e.startTime))} – ${esc(fmtTime(e.endTime))}</span>` },
    { label: 'Venue', render: (e) => esc(e.venue) },
    { label: 'Status', render: (e) => (e.published ? badge('Published', 'green') : badge('Draft')) + (e.upcoming ? '' : ` ${badge('Past')}`) },
    { label: '', render: (e) => `<div class="row" style="justify-content:flex-end"><button class="btn btn-sm btn-ghost" data-edit="${esc(e.id)}" aria-label="Edit">${icon('edit')}</button><button class="btn btn-sm btn-ghost btn-danger" data-del="${esc(e.id)}" aria-label="Delete">${icon('trash')}</button></div>` },
  ], list, 'No exams scheduled'), '', true);
  const open = (e = {}) => formModal({
    title: e.id ? 'Edit exam' : 'Schedule exam', submitLabel: e.id ? 'Save changes' : 'Save exam',
    intro: 'Students are notified when an exam is published or its schedule changes.',
    fields: [
      { name: 'courseId', label: 'Course', type: 'select', required: true, value: e.courseId, options: courseOptions(courses) },
      { name: 'type', label: 'Type', type: 'select', required: true, value: e.type || 'QUIZ', placeholder: false, options: lookups.examTypes.map((t) => [t, titleCase(t)]) },
      { name: 'title', label: 'Title', required: true, full: true, value: e.title },
      { name: 'date', label: 'Date', type: 'date', required: true, value: e.date },
      { name: 'venue', label: 'Venue', required: true, value: e.venue },
      { name: 'startTime', label: 'Start time', type: 'time', required: true, value: e.startTime?.slice(0, 5) },
      { name: 'endTime', label: 'End time', type: 'time', required: true, value: e.endTime?.slice(0, 5) },
      { name: 'totalMarks', label: 'Total marks', type: 'number', required: true, value: e.totalMarks ?? 20, min: 1 },
      { name: 'published', label: 'Publish to students', type: 'checkbox', value: e.id ? e.published : true },
      { name: 'instructions', label: 'Syllabus and instructions', type: 'textarea', full: true, value: e.instructions },
    ],
    onSubmit: async (v) => {
      if (e.id) await api.put(`${base}/${e.id}`, v); else await api.post(base, v);
      toast('Exam saved');
      ctx.reload();
    },
  });
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => open());
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => open(list.find((x) => x.id === b.dataset.edit))));
  ctx.body.querySelectorAll('[data-del]').forEach((b) => b.addEventListener('click', async () => {
    if (!(await confirmDialog('Delete this exam?', 'Delete'))) return;
    if (await act(b, () => api.del(`${base}/${b.dataset.del}`))) ctx.reload();
  }));
}

async function examinations(ctx) {
  await examManager(ctx, '/api/teacher/examinations', await api.get('/api/teacher/courses'));
}

// ---------------------------------------------------------------- marks
async function marks(ctx) {
  const { id, course } = await coursePicker(ctx, 'teacher/marks');
  if (!id) { ctx.body.innerHTML = empty('No courses assigned'); return; }
  ctx.actions.insertAdjacentHTML('beforeend', `<button class="btn btn-primary" data-new>${icon('plus')} New assessment</button>`);
  const [groups, students, lookups] = await Promise.all([api.get(`/api/teacher/marks?courseId=${id}`), api.get(`/api/teacher/courses/${id}/students`), api.get('/api/lookups')]);
  ctx.body.innerHTML = `<div class="alert info">Marks flow: you save a <b>draft</b>, then <b>submit</b> it. The exam office <b>approves</b> and <b>publishes</b> it. Students only see published marks.</div>
  ${panel(`${course.code} assessments`, table([
    { label: 'Assessment', render: (g) => `<b>${esc(g.title)}</b><span class="sub">${esc(titleCase(g.component))}</span>` },
    { label: 'Out of', cls: 'num', render: (g) => num(g.total, 1) },
    { label: 'Average', cls: 'num', render: (g) => num(g.average, 1) },
    { label: 'Students', cls: 'num', render: (g) => g.count },
    { label: 'Status', render: (g) => badge(g.status) },
    { label: '', render: (g, i) => `<div class="row" style="justify-content:flex-end">${g.status === 'DRAFT' ? `<button class="btn btn-sm" data-edit="${esc(g.title)}|${esc(g.component)}">Edit</button><button class="btn btn-sm btn-primary" data-submit="${esc(g.title)}|${esc(g.component)}">Submit</button>` : `<button class="btn btn-sm" data-view="${esc(g.title)}|${esc(g.component)}">View</button>`}</div>` },
  ], groups, 'No assessments yet. Create one to enter marks.'), '', true)}`;
  const find = (key) => { const [t, c] = key.split('|'); return groups.find((g) => g.title === t && g.component === c); };
  const open = (g) => {
    const values = {};
    (g?.entries || []).forEach((e) => { values[e.studentId] = e.obtained; });
    formModal({
      title: g ? `Edit ${g.title}` : 'New assessment', submitLabel: 'Save draft', wide: true,
      fields: [
        { name: 'component', label: 'Component', type: 'select', required: true, value: g?.component || 'QUIZ', placeholder: false, options: lookups.markComponents.map((c) => [c, titleCase(c)]) },
        { name: 'title', label: 'Title', required: true, value: g?.title, placeholder: 'e.g. Quiz 2' },
        { name: 'total', label: 'Out of', type: 'number', required: true, value: g?.total ?? 10, min: 1 },
      ],
      extraHtml: `<div class="full"><label>Marks (leave blank if not entered yet)</label><div class="table-wrap"><table><thead><tr><th>Student</th><th style="width:140px">Marks</th></tr></thead><tbody>
        ${students.map((s) => `<tr><td>${esc(s.fullName)}<span class="sub">${esc(s.studentId)}</span></td><td><input type="number" step="0.5" min="0" data-mark="${esc(s.id)}" value="${esc(values[s.id] ?? '')}" aria-label="Marks for ${esc(s.fullName)}"></td></tr>`).join('')}
        </tbody></table></div></div>`,
      onSubmit: async (v, form) => {
        const entries = [...form.querySelectorAll('[data-mark]')].map((i) => ({ studentId: i.dataset.mark, obtained: i.value === '' ? null : i.value }));
        await api.post('/api/teacher/marks', { courseId: id, component: v.component, title: v.title, total: v.total, entries });
        toast('Marks saved as draft');
        ctx.reload();
      },
    });
  };
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => open(null));
  ctx.body.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => open(find(b.dataset.edit))));
  ctx.body.querySelectorAll('[data-view]').forEach((b) => b.addEventListener('click', () => {
    const g = find(b.dataset.view);
    modal({ title: `${g.title} (${titleCase(g.status)})`, body: table([{ label: 'Student', render: (e) => `${esc(e.name)}<span class="sub">${esc(e.studentCode)}</span>` }, { label: 'Marks', cls: 'num', render: (e) => `${num(e.obtained, 1)} / ${num(g.total, 1)}` }], g.entries) });
  }));
  ctx.body.querySelectorAll('[data-submit]').forEach((b) => b.addEventListener('click', async () => {
    const g = find(b.dataset.submit);
    if (!(await confirmDialog(`Submit "${g.title}" for approval? You cannot edit it afterwards unless the exam office returns it.`, 'Submit', false))) return;
    if (await act(b, () => api.post('/api/teacher/marks/submit', { courseId: id, component: g.component, title: g.title }))) ctx.reload();
  }));
}

// ---------------------------------------------------------------- performance / announcements
async function performance(ctx) {
  const { id } = await coursePicker(ctx, 'teacher/performance');
  if (!id) { ctx.body.innerHTML = empty('No courses assigned'); return; }
  const d = await api.get(`/api/teacher/performance?courseId=${id}`);
  const risk = d.students.filter((s) => s.atRisk);
  ctx.body.innerHTML = `${risk.length ? `<div class="alert warn">${risk.length} student(s) may need attention: below 50% marks or below 75% attendance.</div>` : ''}
  ${panel('', table([
    { label: 'Student', render: (s) => `<b>${esc(s.name)}</b><span class="sub">${esc(s.code)}</span>` },
    { label: 'Marks so far', render: (s) => (s.total ? `${num(s.obtained, 1)} / ${num(s.total, 1)} (${num(s.percent, 1)}%)` : '—') },
    { label: 'Attendance', render: (s) => `<div style="min-width:140px">${num(s.attendance, 1)}% ${bar(s.attendance)}</div>` },
    { label: '', render: (s) => (s.atRisk ? badge('At risk', 'red') : badge('On track', 'green')) },
  ], d.students), '', true)}`;
}

async function announcements(ctx) {
  const [list, courses] = await Promise.all([api.get('/api/teacher/announcements'), api.get('/api/teacher/courses')]);
  ctx.actions.innerHTML = `<button class="btn btn-primary" data-new>${icon('plus')} New announcement</button>`;
  ctx.body.innerHTML = panel('Posted by you', announcementList(list, true), '', true);
  bindAnnouncementDelete(ctx.body, '/api/teacher/announcements', ctx.reload);
  ctx.actions.querySelector('[data-new]').addEventListener('click', () => formModal({
    title: 'New course announcement', submitLabel: 'Publish',
    intro: 'All students enrolled in the course get a notification.',
    fields: [
      { name: 'targetId', label: 'Course', type: 'select', required: true, full: true, options: courseOptions(courses) },
      { name: 'title', label: 'Title', required: true, full: true },
      { name: 'body', label: 'Message', type: 'textarea', required: true, full: true },
      { name: 'important', label: 'Mark as important', type: 'checkbox' },
    ],
    onSubmit: async (v) => { await api.post('/api/teacher/announcements', v); toast('Announcement published'); ctx.reload(); },
  }));
}

export const teacherRoutes = {
  'teacher/dashboard': { title: 'Overview', roles: R, render: dashboard },
  'teacher/courses': { title: 'My courses', roles: R, render: courses },
  'teacher/routine': { title: 'Class routine', roles: R, render: routine },
  'teacher/attendance': { title: 'Attendance', roles: R, render: attendance },
  'teacher/assignments': { title: 'Assignments', roles: R, render: assignments },
  'teacher/examinations': { title: 'Examinations', roles: R, render: examinations },
  'teacher/marks': { title: 'Marks', roles: R, render: marks },
  'teacher/performance': { title: 'Student performance', roles: R, render: performance },
  'teacher/announcements': { title: 'Announcements', roles: R, render: announcements },
};

export { errorBox };
