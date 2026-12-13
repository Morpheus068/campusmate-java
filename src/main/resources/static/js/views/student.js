// Student pages. Every number comes from the REST API.
import { api } from '../api.js';
import {
  esc, icon, badge, bar, stat, empty, table, panel, tabs, fmtDate, fmtDateTime, fmtTime, inDays, num, titleCase,
  formModal, confirmDialog, toast, toastError, monthShort, act, field, readForm, errorBox,
} from '../components.js';
import { aiStrip, bindAiStrip, routineGrid, todayTimeline, announcementList } from './common.js';

const R = ['STUDENT'];

function dateChip(d) {
  const x = new Date(d + 'T00:00:00');
  return `<div class="date-chip">${esc(monthShort(d))}<b>${x.getDate()}</b></div>`;
}

export function examList(exams) {
  if (!exams.length) return empty('No upcoming exams', 'Published exams of your courses will show up here.', 'clipboard');
  return `<ul class="list">${exams.map((e) => `<li class="list-item">${dateChip(e.date)}<div class="grow">
    <b>${esc(e.title)}</b><div class="muted">${esc(fmtTime(e.startTime))} – ${esc(fmtTime(e.endTime))}, ${esc(e.venue)}</div></div>
    <div style="text-align:right">${badge(e.type)}<div class="muted" style="margin-top:4px">${esc(inDays(e.daysLeft))}</div></div></li>`).join('')}</ul>`;
}

// ---------------------------------------------------------------- dashboard
async function dashboard(ctx) {
  const d = await api.get('/api/student/dashboard');
  const s = d.stats;
  const p = d.profile;
  ctx.body.innerHTML = `
  ${aiStrip(['Plan my study week', 'Make reminders for my exams', 'Explain inheritance in Java', 'How is my attendance?'])}
  <div class="stats">
    ${stat('CGPA', num(s.cgpa), `${num(s.creditsEarned, 1)} credits earned`)}
    ${stat('Attendance', `${num(s.attendance, 1)}%`, `Minimum ${num(s.minAttendance, 0)}%`, s.attendance < s.minAttendance)}
    ${stat('This semester', `${s.courses} courses`, `${num(s.credits, 1)} credit hours`)}
    ${stat('Coming up', `${s.upcomingExams} exams`, `${s.pendingAssignments} assignments pending`)}
  </div>
  <section class="panel today" style="margin-bottom:16px">
    <div class="spread"><div><h2>Today, ${esc(new Date().toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' }))}</h2>
    <div class="muted">${esc(p.fullName)} – ${esc(p.studentId)} – ${esc(p.programName)} – Batch ${esc(p.batch || '-')}, Section ${esc(p.section || '-')} – ${esc(p.semesterName)}</div></div>
    <a class="btn btn-sm" href="#/student/routine">Full routine</a></div>
    ${todayTimeline(d.todayClasses)}
  </section>
  <div class="grid grid-main">
    <div class="stack">
      ${panel('Upcoming exams', examList(d.upcomingExams), '<a class="btn btn-sm btn-ghost" href="#/student/examinations">All exams</a>', true)}
      ${panel('Pending assignments', d.pendingAssignments.length ? `<ul class="list">${d.pendingAssignments.map((a) => `<li class="list-item"><div class="grow">
          <b>${esc(a.title)}</b><div class="muted">${esc(a.courseCode)} – due ${esc(fmtDateTime(a.deadline))}</div></div>
          ${a.overdue ? badge('Overdue', 'red') : badge(a.progress)}</li>`).join('')}</ul>` : empty('All caught up', 'No pending assignments.', 'checkCircle'),
        '<a class="btn btn-sm btn-ghost" href="#/student/assignments">All assignments</a>', true)}
      ${panel('Semester GPA', d.semesters.length ? table([
        { label: 'Semester', render: (x) => esc(x.semesterName) },
        { label: 'Credits', cls: 'num', render: (x) => num(x.credits, 1) },
        { label: 'GPA', cls: 'num', render: (x) => `<b>${num(x.gpa)}</b>` },
        { label: 'CGPA after', cls: 'num', render: (x) => num(x.cgpaAfter) },
      ], d.semesters) : empty('No published results yet'), '<a class="btn btn-sm btn-ghost" href="#/student/results">Results</a>', true)}
    </div>
    <div class="stack">
      ${panel('Attendance', d.attendance.length ? d.attendance.map((a) => `<div style="margin-bottom:12px"><div class="spread" style="font-size:.85rem;margin-bottom:4px">
          <span><b>${esc(a.code)}</b> ${a.belowMinimum ? badge('Below minimum', 'red') : ''}</span><span>${num(a.percent, 1)}%</span></div>${bar(a.percent, a.minimum)}</div>`).join('')
        : empty('No attendance yet'), '<a class="btn btn-sm btn-ghost" href="#/student/attendance">Details</a>')}
      ${panel('Reminders', d.reminders.length ? `<ul class="list">${d.reminders.map((r) => `<li class="list-item"><div class="grow"><b>${esc(r.title)}</b><div class="muted">${r.dueAt ? esc(fmtDateTime(r.dueAt)) : 'No due date'}</div></div>${r.source === 'AUTOMATION' ? badge('Auto-pilot', 'blue') : r.source === 'AI' ? badge('AI') : ''}</li>`).join('')}</ul>`
        : empty('No reminders'), '<a class="btn btn-sm btn-ghost" href="#/reminders">Manage</a>', true)}
      ${panel('Announcements', announcementList(d.announcements), '<a class="btn btn-sm btn-ghost" href="#/announcements">All</a>', true)}
    </div>
  </div>`;
  bindAiStrip(ctx.body);
}

// ---------------------------------------------------------------- courses
function courseCard(c, actionHtml = '') {
  return `<article class="panel course-card">
    <div class="spread"><span class="course-code">${esc(c.code)}</span>${badge(c.policy)}</div>
    <h3>${esc(c.title)}</h3>
    <div class="course-meta"><span>${esc(c.teacherName)}${c.teacherTitle ? `, ${esc(c.teacherTitle)}` : ''}</span>
      <span>${esc(c.scheduleText || 'Schedule to be announced')}</span><span>${esc(c.rooms || '')}</span>
      <span>${num(c.credits, 1)} credits – ${c.seatsLeft} of ${c.capacity} seats left${c.prerequisites?.length ? ` – needs ${esc(c.prerequisites.join(', '))}` : ''}</span></div>
    ${c.description ? `<p class="muted" style="margin:0">${esc(c.description)}</p>` : ''}
    ${actionHtml}</article>`;
}

async function courses(ctx) {
  const tab = ctx.params.get('tab') || (ctx.params.get('q') ? 'browse' : 'mine');
  const q = ctx.params.get('q') || '';
  const lookups = await api.get('/api/lookups');
  ctx.body.innerHTML = tabs([['mine', 'My courses'], ['browse', 'Browse and enroll'], ['history', 'Enrollment history']], tab) + '<div data-tab-body></div>';
  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/student/courses?tab=${b.dataset.tab}`; }));
  const el = ctx.body.querySelector('[data-tab-body]');

  if (tab === 'mine') {
    const [mine, history] = await Promise.all([api.get('/api/student/courses'), api.get('/api/student/enrollments')]);
    const pending = history.filter((h) => h.status === 'PENDING_APPROVAL');
    const credits = mine.reduce((a, c) => a + c.credits, 0);
    el.innerHTML = `<p class="muted">${mine.length} courses, ${num(credits, 1)} of ${num(lookups.maxCredits, 0)} credit hours.${pending.length ? ` ${pending.length} request(s) waiting for approval.` : ''}</p>
      ${mine.length ? `<div class="course-grid">${mine.map((c) => {
        const enr = history.find((h) => h.courseId === c.id && h.status === 'ENROLLED');
        return courseCard(c, `<div class="foot"><a class="btn btn-sm" href="mailto:${esc(c.teacherEmail || '')}">${icon('user')} Contact teacher</a>${enr ? `<button class="btn btn-sm btn-danger" data-drop="${esc(enr.id)}" data-code="${esc(c.code)}">Drop</button>` : ''}</div>`);
      }).join('')}</div>` : empty('You are not enrolled in any course', 'Browse this semester\'s courses to enroll.', 'book', '<a class="btn btn-primary" href="#/student/courses?tab=browse">Browse courses</a>')}`;
    el.querySelectorAll('[data-drop]').forEach((b) => b.addEventListener('click', async () => {
      if (!(await confirmDialog(`Drop ${b.dataset.code}? You can enroll again while the add/drop period is open.`, 'Drop course'))) return;
      if (await act(b, () => api.del(`/api/student/enrollments/${b.dataset.drop}`))) ctx.reload();
    }));
  }

  if (tab === 'browse') {
    const dept = ctx.params.get('dept') || '';
    el.innerHTML = `<form class="row" data-filter style="margin-bottom:16px">
      <input name="q" value="${esc(q)}" placeholder="Search by code or title" style="max-width:320px">
      <select name="dept" class="inline-select"><option value="">All departments</option>${lookups.departments.map((d) => `<option value="${esc(d.id)}" ${d.id === dept ? 'selected' : ''}>${esc(d.code)} – ${esc(d.name)}</option>`).join('')}</select>
      <button class="btn">Search</button></form><div data-list>${'<div class="loading"><span class="spinner"></span></div>'}</div>`;
    el.querySelector('[data-filter]').addEventListener('submit', (e) => {
      e.preventDefault();
      window.location.hash = `#/student/courses?tab=browse&q=${encodeURIComponent(e.target.q.value)}&dept=${encodeURIComponent(e.target.dept.value)}`;
    });
    const list = await api.get(`/api/courses?q=${encodeURIComponent(q)}&departmentId=${encodeURIComponent(dept)}`);
    el.querySelector('[data-list]').innerHTML = list.length ? `<div class="course-grid">${list.map((c) => {
      const ok = !c.problems.length;
      const label = c.policy === 'APPROVAL_REQUIRED' ? 'Request enrollment' : 'Enroll';
      return courseCard(c, `${ok ? '' : `<p class="problems">${c.problems.map(esc).join('<br>')}</p>`}
        <div class="foot"><span class="muted">${esc(c.semesterName)}</span><button class="btn btn-sm ${ok ? 'btn-primary' : ''}" data-enroll="${esc(c.id)}" ${ok ? '' : 'disabled'}>${label}</button></div>`);
    }).join('')}</div>` : empty('No courses match', 'Try another search.', 'search');
    el.querySelectorAll('[data-enroll]').forEach((b) => b.addEventListener('click', async () => {
      const res = await act(b, () => api.post('/api/student/enrollments', { courseId: b.dataset.enroll }));
      if (res) ctx.reload();
    }));
  }

  if (tab === 'history') {
    const history = await api.get('/api/student/enrollments');
    el.innerHTML = panel('', table([
      { label: 'Course', render: (h) => `<b>${esc(h.courseCode)}</b><span class="sub">${esc(h.courseTitle)}</span>` },
      { label: 'Semester', render: (h) => esc(h.semesterName) },
      { label: 'Credits', cls: 'num', render: (h) => num(h.credits, 1) },
      { label: 'Status', render: (h) => badge(h.status) + (h.note ? `<span class="sub">${esc(h.note)}</span>` : '') },
      { label: 'Requested', render: (h) => esc(fmtDate(h.createdAt)) },
    ], history, 'No enrollments yet'), '', true);
  }
}

// ---------------------------------------------------------------- routine / attendance
async function routine(ctx) {
  const sec = ctx.params.get('section') || '';
  const d = await api.get('/api/student/routine' + (sec ? `?section=${encodeURIComponent(sec)}` : ''));
  const secs = d.sections || [];
  ctx.actions.innerHTML = `<div class="row" style="gap:8px;flex-wrap:wrap">
    <input type="search" list="stu-sec-list" placeholder="Search batch/section (e.g. 72-T)" value="${d.selectedSection === 'MY' ? '' : esc(d.selectedSection || '')}" style="min-width:220px" data-sec-input>
    <datalist id="stu-sec-list">${secs.map((s) => `<option value="${esc(s)}">`).join('')}</datalist>
    <select aria-label="Section" data-sec-sel>
      <option value="MY" ${d.selectedSection === 'MY' ? 'selected' : ''}>My enrolled courses</option>
      ${secs.map((s) => `<option value="${esc(s)}" ${s === d.selectedSection ? 'selected' : ''}>Section ${esc(s)}</option>`).join('')}
    </select>
  </div>`;
  const go = (val) => { window.location.hash = `#/student/routine?section=${encodeURIComponent(val || 'MY')}`; };
  ctx.actions.querySelector('[data-sec-sel]').addEventListener('change', (e) => go(e.target.value));
  const inp = ctx.actions.querySelector('[data-sec-input]');
  inp.addEventListener('change', (e) => { if (e.target.value.trim()) go(e.target.value.trim()); });
  inp.addEventListener('keydown', (e) => { if (e.key === 'Enter') { e.preventDefault(); go(inp.value.trim() || 'MY'); } });
  ctx.body.innerHTML = routineGrid(d.rows || []);
}

async function attendance(ctx) {
  const list = await api.get('/api/student/attendance');
  if (!list.length) { ctx.body.innerHTML = empty('No attendance records yet', '', 'checkCircle'); return; }
  const low = list.filter((a) => a.belowMinimum);
  ctx.body.innerHTML = `${low.length ? `<div class="alert warn">Your attendance is below ${num(low[0].minimum, 0)}% in ${low.map((a) => esc(a.code)).join(', ')}. ${low.map((a) => `Attend the next ${a.classesNeeded} ${esc(a.code)} classes in a row to get back above the minimum.`).join(' ')}</div>` : ''}
  <div class="grid grid-2">${list.map((a) => `<section class="panel"><div class="panel-body">
    <div class="spread"><div><span class="course-code">${esc(a.code)}</span><h3>${esc(a.title)}</h3></div><div class="stat-value" style="font-size:1.5rem;${a.belowMinimum ? 'color:#DC2626' : ''}">${num(a.percent, 1)}%</div></div>
    <div style="margin:10px 0">${bar(a.percent, a.minimum)}</div>
    <div class="row muted"><span>${a.total} classes</span><span>${a.present} present</span><span>${a.late} late</span><span>${a.absent} absent</span><span>${a.excused} excused</span></div>
    <details style="margin-top:10px"><summary class="muted" style="cursor:pointer">Class-by-class history</summary>
      ${table([{ label: 'Date', render: (h) => esc(fmtDate(h.date)) }, { label: 'Topic', render: (h) => esc(h.topic || '') }, { label: 'Status', render: (h) => badge(h.status) }], a.history)}
    </details></div></section>`).join('')}</div>
  <p class="muted" style="margin-top:12px">Late counts as present. Excused absences are not counted.</p>`;
}

// ---------------------------------------------------------------- exams / assignments
async function examinations(ctx) {
  const tab = ctx.params.get('tab') || 'upcoming';
  const all = await api.get('/api/student/examinations');
  const list = all.filter((e) => (tab === 'upcoming' ? e.upcoming : !e.upcoming));
  if (tab === 'past') list.reverse();
  ctx.body.innerHTML = tabs([['upcoming', `Upcoming (${all.filter((e) => e.upcoming).length})`], ['past', 'Past']], tab)
    + (list.length ? `<div class="stack">${list.map((e) => `<section class="panel"><div class="panel-body"><div class="row" style="align-items:flex-start">
      ${dateChip(e.date)}<div style="flex:1;min-width:220px"><div class="spread"><div><span class="course-code">${esc(e.courseCode)}</span> <span class="muted">${esc(e.courseTitle)}</span></div>${badge(e.type)}</div>
      <h3 style="margin:4px 0">${esc(e.title)}</h3>
      <div class="row muted"><span>${icon('clock').replace('<svg', '<svg width="14" height="14"')} ${esc(fmtTime(e.startTime))} – ${esc(fmtTime(e.endTime))}</span><span>${esc(e.venue)}</span><span>${num(e.totalMarks, 1)} marks</span><span><b>${esc(inDays(e.daysLeft))}</b></span></div>
      ${e.instructions ? `<p style="margin:8px 0 0">${esc(e.instructions)}</p>` : ''}</div></div></div></section>`).join('')}</div>`
      : empty(tab === 'upcoming' ? 'No upcoming exams' : 'No past exams', '', 'clipboard'));
  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/student/examinations?tab=${b.dataset.tab}`; }));
}

async function assignments(ctx) {
  const tab = ctx.params.get('tab') || 'pending';
  const all = await api.get('/api/student/assignments');
  const done = (a) => a.progress === 'SUBMITTED' || a.progress === 'COMPLETED';
  const list = tab === 'pending' ? all.filter((a) => !done(a)) : all.filter(done);
  ctx.body.innerHTML = tabs([['pending', `To do (${all.filter((a) => !done(a)).length})`], ['done', 'Done']], tab)
    + (list.length ? `<div class="stack">${list.map((a) => `<section class="panel"><div class="panel-body">
      <div class="spread"><div><span class="course-code">${esc(a.courseCode)}</span> <span class="muted">${esc(a.courseTitle)}</span></div>
      <div class="row">${a.overdue && !done(a) ? badge('Overdue', 'red') : ''}${badge(a.progress)}</div></div>
      <h3 style="margin:4px 0">${esc(a.title)}</h3>
      <p style="white-space:pre-wrap">${esc(a.description)}</p>
      <div class="row muted"><span>Due ${esc(fmtDateTime(a.deadline))}</span><span>${num(a.totalMarks, 1)} marks</span>
        ${a.marksObtained !== undefined && a.marksObtained !== null ? `<span><b>Your marks: ${num(a.marksObtained, 1)}</b></span>` : ''}
        ${a.attachmentUrl ? `<a href="${esc(a.attachmentUrl)}" target="_blank" rel="noopener">${icon('download').replace('<svg', '<svg width="14" height="14"')} Attachment</a>` : ''}</div>
      ${a.submissionText ? `<div class="alert info" style="margin:10px 0 0">Your submission: ${esc(a.submissionText)}${a.submittedAt ? ` (${esc(fmtDateTime(a.submittedAt))})` : ''}</div>` : ''}
      ${a.progress !== 'SUBMITTED' ? `<div class="row" style="margin-top:12px">
        <select class="inline-select" data-progress="${esc(a.id)}" aria-label="Progress" style="min-width:170px">${['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'].map((s) => `<option value="${s}" ${a.progress === s ? 'selected' : ''}>${titleCase(s)}</option>`).join('')}</select>
        <button class="btn btn-primary btn-sm" data-submit="${esc(a.id)}">${icon('upload')} Submit</button></div>` : ''}
    </div></section>`).join('')}</div>` : empty(tab === 'pending' ? 'Nothing due' : 'Nothing submitted yet', '', 'file'));
  ctx.body.querySelectorAll('[data-tab]').forEach((b) => b.addEventListener('click', () => { window.location.hash = `#/student/assignments?tab=${b.dataset.tab}`; }));
  ctx.body.querySelectorAll('[data-progress]').forEach((s) => s.addEventListener('change', async () => {
    try { await api.put(`/api/student/assignments/${s.dataset.progress}/progress`, { status: s.value }); toast('Progress saved'); ctx.reload(); } catch (err) { toastError(err); }
  }));
  ctx.body.querySelectorAll('[data-submit]').forEach((b) => b.addEventListener('click', () => {
    const a = all.find((x) => x.id === b.dataset.submit);
    formModal({
      title: `Submit: ${a.title}`, submitLabel: 'Submit assignment',
      intro: 'Paste a link to your work (GitHub, Google Drive, OneDrive) or write your answer. You cannot change it after submitting.',
      fields: [{ name: 'submissionText', label: 'Link or answer', type: 'textarea', required: true, full: true, value: a.submissionText }],
      onSubmit: async (v) => { await api.put(`/api/student/assignments/${a.id}/progress`, { status: 'SUBMITTED', submissionText: v.submissionText }); toast('Assignment submitted'); ctx.reload(); },
    });
  }));
}

// ---------------------------------------------------------------- results / planner
async function results(ctx) {
  const d = await api.get('/api/student/results');
  const t = d.transcript;
  ctx.body.innerHTML = `<div class="stats">${stat('CGPA', num(t.cgpa))}${stat('Credits completed', num(t.creditsCompleted, 1))}${stat('Credits earned', num(t.creditsEarned, 1))}${stat('Semesters', t.semesters.length)}</div>
  <div class="grid grid-main"><div class="stack">
    ${panel('Current semester marks', d.current.some((c) => c.marks.length) ? d.current.map((c) => `<div style="margin-bottom:16px">
        <div class="spread"><b>${esc(c.code)} ${esc(c.title)}</b><span class="muted">${c.total ? `${num(c.obtained, 1)} / ${num(c.total, 1)} (${num(c.percent, 1)}%)` : 'No marks published yet'}</span></div>
        ${c.marks.length ? table([{ label: 'Assessment', render: (m) => `${esc(m.title)} <span class="sub">${esc(titleCase(m.component))}</span>` }, { label: 'Marks', cls: 'num', render: (m) => `${num(m.obtained, 1)} / ${num(m.total, 1)}` }], c.marks) : ''}</div>`).join('')
      : empty('No published marks yet', 'Marks appear here after your teacher submits them and the exam office publishes them.', 'award'))}
    ${t.semesters.slice().reverse().map((s) => panel(`${s.semesterName}`, table([
      { label: 'Course', render: (c) => `<b>${esc(c.courseCode)}</b><span class="sub">${esc(c.courseTitle)}</span>` },
      { label: 'Credits', cls: 'num', render: (c) => num(c.credits, 1) },
      { label: 'Grade', render: (c) => `<b>${esc(c.gradeLetter)}</b>` },
      { label: 'Point', cls: 'num', render: (c) => num(c.gradePoint) },
    ], s.courses), `<span class="badge blue">GPA ${num(s.gpa)}</span><span class="badge">CGPA ${num(s.cgpaAfter)}</span>`, true)).join('')}
  </div><div class="stack">
    ${panel('Grading scale', table([{ label: 'Marks', render: (g) => `${num(g.minPercent, 0)}%+` }, { label: 'Grade', render: (g) => `<b>${esc(g.letter)}</b>` }, { label: 'Point', cls: 'num', render: (g) => num(g.point) }], t.scale), '', true)}
    ${panel('Plan ahead', '<p class="muted">Try different grades for this semester and see what happens to your CGPA. Your official results are never changed.</p><a class="btn btn-primary" href="#/student/planner">Open CGPA planner</a>')}
  </div></div>`;
}

async function planner(ctx) {
  const [lookups, mine, plans, res] = await Promise.all([api.get('/api/lookups'), api.get('/api/student/courses'), api.get('/api/student/cgpa/plans'), api.get('/api/student/results')]);
  const grades = lookups.gradeLetters;
  let rows = mine.length ? mine.map((c) => ({ title: `${c.code} ${c.title}`, credits: c.credits, grade: 'A' })) : [{ title: '', credits: 3, grade: 'A' }];
  const rowHtml = (r, i) => `<tr data-row="${i}"><td><input name="title" value="${esc(r.title)}" aria-label="Course"></td>
    <td style="width:110px"><input name="credits" type="number" step="0.5" min="0.5" max="6" value="${esc(r.credits)}" aria-label="Credits"></td>
    <td style="width:110px"><select name="grade" aria-label="Grade">${grades.map((g) => `<option ${g === r.grade ? 'selected' : ''}>${g}</option>`).join('')}</select></td>
    <td style="width:50px"><button class="btn btn-sm btn-ghost btn-danger" data-remove="${i}" aria-label="Remove">${icon('x')}</button></td></tr>`;
  ctx.body.innerHTML = `<div class="grid grid-main"><div class="stack">
    ${panel('Expected grades', `<p class="muted">Current CGPA <b>${num(res.transcript.cgpa)}</b> from ${num(res.transcript.creditsCompleted, 1)} credits.</p>
      <div class="table-wrap"><table><thead><tr><th>Course</th><th>Credits</th><th>Grade</th><th></th></tr></thead><tbody data-rows></tbody></table></div>
      <div class="row" style="margin-top:12px"><button class="btn btn-sm" data-add>${icon('plus')} Add course</button>
      <label class="row" style="margin:0 0 0 auto">Target CGPA <input name="target" type="number" step="0.01" min="0" max="4" style="width:100px" placeholder="e.g. 3.75"></label>
      <button class="btn btn-primary" data-calc>Calculate</button></div><div data-out style="margin-top:14px"></div>`)}
  </div><div class="stack">${panel('Saved plans', plans.length ? `<ul class="list">${plans.map((p) => `<li class="list-item"><div class="grow"><b>${esc(p.name)}</b><div class="muted">GPA ${num(p.projectedGpa)}, CGPA ${num(p.projectedCgpa)} – ${esc(fmtDate(p.updatedAt))}</div></div>
      <button class="btn btn-sm" data-load="${esc(p.id)}">Load</button><button class="btn btn-sm btn-ghost btn-danger" data-delplan="${esc(p.id)}" aria-label="Delete">${icon('trash')}</button></li>`).join('')}</ul>` : empty('No saved plans', 'Calculate a scenario and save it to compare later.', 'calc'), '', true)}</div></div>`;
  const tbody = ctx.body.querySelector('[data-rows]');
  const read = () => [...tbody.querySelectorAll('tr')].map((tr) => ({ title: tr.querySelector('[name=title]').value, credits: tr.querySelector('[name=credits]').value, grade: tr.querySelector('[name=grade]').value }));
  const draw = () => { tbody.innerHTML = rows.map(rowHtml).join(''); };
  draw();
  tbody.addEventListener('click', (e) => { const b = e.target.closest('[data-remove]'); if (b) { rows = read(); rows.splice(Number(b.dataset.remove), 1); draw(); } });
  ctx.body.querySelector('[data-add]').addEventListener('click', () => { rows = read(); rows.push({ title: '', credits: 3, grade: 'A' }); draw(); });
  const out = ctx.body.querySelector('[data-out]');
  ctx.body.querySelector('[data-calc]').addEventListener('click', async () => {
    const target = ctx.body.querySelector('[name=target]').value;
    const body = { entries: read(), ...(target ? { targetCgpa: target } : {}) };
    try {
      const r = (await api.post('/api/student/cgpa/simulate', body)).data;
      out.innerHTML = `<div class="stats" style="grid-template-columns:repeat(3,minmax(0,1fr))">${stat('Projected GPA', num(r.projectedGpa))}${stat('Projected CGPA', num(r.projectedCgpa), `${r.change >= 0 ? '+' : ''}${num(r.change)} from now`)}${stat('Credits planned', num(r.plannedCredits, 1))}</div>
        ${r.targetCgpa !== undefined ? `<div class="alert ${r.targetReachable ? 'info' : 'warn'}">To reach a CGPA of ${num(r.targetCgpa)} you need a GPA of <b>${num(r.requiredGpa)}</b> in these courses.${r.targetReachable ? '' : ' That is above 4.00, so it is not reachable this semester alone.'}</div>` : ''}
        <div class="row"><input name="planName" placeholder="Name this plan, e.g. Best case" style="max-width:260px"><button class="btn" data-save>Save plan</button></div>`;
      out.querySelector('[data-save]').addEventListener('click', async (e) => {
        const name = out.querySelector('[name=planName]').value;
        if (await act(e.target, () => api.post('/api/student/cgpa/plans', { ...body, name }))) ctx.reload();
      });
    } catch (err) { out.innerHTML = errorBox(err); }
  });
  ctx.body.querySelectorAll('[data-load]').forEach((b) => b.addEventListener('click', () => {
    const p = plans.find((x) => x.id === b.dataset.load);
    rows = p.entries.map((e) => ({ title: e.title || '', credits: e.credits, grade: e.grade }));
    draw();
    toast(`Loaded "${p.name}"`);
  }));
  ctx.body.querySelectorAll('[data-delplan]').forEach((b) => b.addEventListener('click', async () => {
    if (await act(b, () => api.del(`/api/student/cgpa/plans/${b.dataset.delplan}`))) ctx.reload();
  }));
}

// ---------------------------------------------------------------- teacher feedback
async function feedback(ctx) {
  const list = await api.get('/api/student/teacher-evaluations');
  ctx.body.innerHTML = `<div class="alert info">Your feedback is anonymous. Teachers only see the average rating and comments, never your name.</div>
  ${list.length ? `<div class="course-grid">${list.map((c) => `<article class="panel course-card"><span class="course-code">${esc(c.code)}</span><h3>${esc(c.teacherName)}</h3><div class="muted">${esc(c.title)}</div>
    <div class="foot">${c.evaluated ? badge('Feedback sent', 'green') : `<button class="btn btn-primary btn-sm" data-rate="${esc(c.id)}">${icon('star')} Give feedback</button>`}</div></article>`).join('')}</div>` : empty('No courses to evaluate', '', 'star')}`;
  ctx.body.querySelectorAll('[data-rate]').forEach((b) => b.addEventListener('click', () => {
    const c = list.find((x) => x.id === b.dataset.rate);
    formModal({
      title: `Feedback for ${c.teacherName}`, submitLabel: 'Send feedback',
      fields: [
        { name: 'rating', label: 'Overall rating', type: 'select', required: true, full: true, value: '5', placeholder: false, options: [[5, '5 – Excellent'], [4, '4 – Good'], [3, '3 – Average'], [2, '2 – Poor'], [1, '1 – Very poor']] },
        { name: 'comment', label: 'Comment (optional)', type: 'textarea', full: true, placeholder: 'What works well? What could be better?' },
      ],
      onSubmit: async (v) => { await api.post('/api/student/teacher-evaluations', { courseId: c.id, rating: Number(v.rating), comment: v.comment }); toast('Thank you for your feedback'); ctx.reload(); },
    });
  }));
}

export const studentRoutes = {
  'student/dashboard': { title: 'Overview', roles: R, render: dashboard },
  'student/courses': { title: 'Courses', roles: R, subtitle: 'Your courses this semester, and the catalogue to enroll in more.', render: courses },
  'student/routine': { title: 'Class routine', roles: R, subtitle: 'Your weekly schedule.', render: routine },
  'student/attendance': { title: 'Attendance', roles: R, render: attendance },
  'student/examinations': { title: 'Examinations', roles: R, render: examinations },
  'student/assignments': { title: 'Assignments', roles: R, render: assignments },
  'student/results': { title: 'Results & CGPA', roles: R, subtitle: 'Only officially published results are shown.', render: results },
  'student/planner': { title: 'CGPA planner', roles: R, crumbs: ['Results'], subtitle: 'What-if calculations. Nothing here changes your official results.', render: planner },
  'student/feedback': { title: 'Teacher feedback', roles: R, render: feedback },
};

export { field, readForm };
