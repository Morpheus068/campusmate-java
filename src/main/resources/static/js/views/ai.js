// CampusMate AI chat. All requests go through the Java backend; no API key ever reaches the browser.
import { api } from '../api.js';
import { esc, icon, markdown, timeAgo, confirmDialog, toast, toastError } from '../components.js';

const PROMPTS = {
  STUDENT: ['Plan my study schedule for this week and save it as reminders', 'Which exams are coming up and what should I revise first?',
    'Am I at risk anywhere with attendance?', 'If I get A in all my current courses, what will my CGPA be?', 'Explain polymorphism in Java with a simple example',
    'Help me understand pointers in C'],
  TEACHER: ['Which students in my courses have low attendance?', 'Draft an announcement reminding students about the upcoming quiz',
    'Show me how my students are performing in CSE-221', 'Create a reminder to prepare next week\'s lecture slides'],
  ADMIN: ['Give me an overview of the system today', 'List pending enrollment requests', 'Which students are below the attendance minimum?', 'Run auto-pilot for all students'],
};

async function aiPage(ctx) {
  const role = ctx.session.role;
  const status = await api.get('/api/ai/status');
  let conversations = await api.get('/api/ai/conversations');
  let current = ctx.params.get('c') || null;
  let messages = [];
  let busy = false;

  ctx.actions.innerHTML = `<span class="muted">${status.configured ? `${esc(status.provider)} – ${esc(status.model)} – ${status.usage.today}/${status.usage.dailyLimit} messages today` : ''}</span>`;
  ctx.body.innerHTML = `${status.configured ? '' : `<div class="alert warn"><b>CampusMate AI is not set up yet.</b> ${esc(status.message)}<br>Auto-pilot reminders and every other feature still work without it.</div>`}
  <div class="ai-layout">
    <section class="panel conv-list"><div class="panel-head" style="padding-bottom:10px"><h2>Chats</h2><button class="btn btn-sm btn-ai" data-new>${icon('plus')} New chat</button></div>
      <div class="conv-items" data-convs></div>
      <div style="padding:10px;border-top:1px solid var(--border)"><button class="btn btn-sm btn-ghost btn-danger" data-clear style="width:100%">Clear all chats</button></div></section>
    <section class="panel chat"><div class="chat-scroll" data-scroll aria-live="polite"></div>
      <form class="composer" data-form><textarea name="m" rows="1" placeholder="${status.configured ? 'Message CampusMate AI… (Enter to send, Shift+Enter for a new line)' : 'AI is not configured'}" ${status.configured ? '' : 'disabled'} aria-label="Message"></textarea>
      <button class="btn btn-ai" type="submit" ${status.configured ? '' : 'disabled'} aria-label="Send">${icon('send')}</button></form></section>
  </div>`;

  const convEl = ctx.body.querySelector('[data-convs]');
  const scroll = ctx.body.querySelector('[data-scroll]');
  const form = ctx.body.querySelector('[data-form]');
  const input = form.m;

  const drawConvs = () => {
    convEl.innerHTML = conversations.length ? conversations.map((c) => `<div class="conv-item ${c.id === current ? 'active' : ''}" data-open="${esc(c.id)}" tabindex="0" role="button">
      <span title="${esc(c.title)}">${esc(c.title)}</span><button class="btn btn-sm btn-ghost" data-delc="${esc(c.id)}" aria-label="Delete chat">${icon('trash')}</button></div>`).join('')
      : '<p class="muted" style="padding:10px">No chats yet.</p>';
  };

  const actionChips = (actions = []) => (actions.length ? `<div class="actions-done">${actions.map((a) => `<span class="action-chip ${!a.ok ? 'fail' : a.writes ? 'write' : ''}">${icon(!a.ok ? 'x' : a.writes ? 'zap' : 'check')}${esc(a.label)}</span>`).join('')}</div>` : '');

  const msgHtml = (m, i) => (m.role === 'user'
    ? `<div class="msg user"><div class="bubble">${esc(m.content)}</div></div>`
    : `<div class="msg assistant"><div class="who-icon">${icon('sparkles')}</div><div style="min-width:0">${actionChips(m.actions)}<div class="bubble">${markdown(m.content)}</div>
       <div class="msg-tools"><button class="btn btn-sm btn-ghost" data-copy="${i}">${icon('copy')} Copy</button>${m.at ? `<small style="align-self:center">${esc(timeAgo(m.at))}</small>` : ''}</div></div></div>`);

  const drawMessages = (typing = false) => {
    if (!messages.length && !typing) {
      scroll.innerHTML = `<div class="welcome"><div class="ai-big">${icon('sparkles')}</div><h2>Hi ${esc(ctx.user.fullName.split(' ')[0])}, how can I help?</h2>
        <p class="muted">I can read your CampusMate data and do things for you: plan your study time, create reminders, check attendance and results${role === 'TEACHER' ? ', schedule exams, create assignments and post announcements' : role === 'ADMIN' ? ', review approvals and run auto-pilot' : ''}. I can also explain any topic step by step.</p>
        <div class="row">${PROMPTS[role].map((p) => `<button class="chip" data-prompt="${esc(p)}" ${status.configured ? '' : 'disabled'}>${esc(p)}</button>`).join('')}</div>
        <details style="margin-top:18px;text-align:left"><summary class="muted" style="cursor:pointer">What can CampusMate AI do for me? (${status.tools.length} tools)</summary>
        <ul style="font-size:.85rem">${status.tools.map((t) => `<li><b>${esc(t.name.replace(/_/g, ' '))}</b>${t.writes ? ' (takes action)' : ''}: ${esc(t.description)}</li>`).join('')}</ul></details></div>`;
      return;
    }
    scroll.innerHTML = messages.map(msgHtml).join('') + (typing ? `<div class="msg assistant"><div class="who-icon">${icon('sparkles')}</div><div class="bubble typing" aria-label="CampusMate AI is thinking"><span></span><span></span><span></span></div></div>` : '');
    scroll.scrollTop = scroll.scrollHeight;
  };

  const openConversation = async (id) => {
    current = id;
    drawConvs();
    if (!id) { messages = []; drawMessages(); return; }
    scroll.innerHTML = '<div class="loading"><span class="spinner"></span></div>';
    try {
      messages = (await api.get(`/api/ai/conversations/${id}`)).messages;
      drawMessages();
    } catch (err) { toastError(err); current = null; messages = []; drawMessages(); }
  };

  const send = async (text) => {
    text = text.trim();
    if (!text || busy || !status.configured) return;
    busy = true;
    input.value = '';
    messages.push({ role: 'user', content: text });
    drawMessages(true);
    try {
      const res = (await api.post('/api/ai/chat', { conversationId: current, message: text })).data;
      const isNew = !current;
      current = res.conversationId;
      messages.push(res.message);
      if (isNew) conversations = [{ id: res.conversationId, title: res.title }, ...conversations];
      drawConvs();
      drawMessages();
      if ((res.message.actions || []).some((a) => a.writes && a.ok)) { toast('CampusMate AI made changes for you'); ctx.refreshUnread(); }
    } catch (err) {
      messages.push({ role: 'assistant', content: `**Could not get an answer.** ${err.message || ''}` });
      drawMessages();
    } finally {
      busy = false;
      input.focus();
    }
  };

  drawConvs();
  await openConversation(current);

  form.addEventListener('submit', (e) => { e.preventDefault(); send(input.value); });
  input.addEventListener('keydown', (e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(input.value); } });
  input.addEventListener('input', () => { input.style.height = 'auto'; input.style.height = `${Math.min(160, input.scrollHeight)}px`; });
  ctx.body.querySelector('[data-new]').addEventListener('click', () => openConversation(null));
  ctx.body.querySelector('[data-clear]').addEventListener('click', async () => {
    if (!(await confirmDialog('Delete all your CampusMate AI chats?', 'Delete all'))) return;
    try { await api.del('/api/ai/conversations'); conversations = []; openConversation(null); toast('All chats deleted'); } catch (err) { toastError(err); }
  });
  convEl.addEventListener('click', async (e) => {
    const del = e.target.closest('[data-delc]');
    if (del) {
      e.stopPropagation();
      if (!(await confirmDialog('Delete this chat?', 'Delete'))) return;
      try {
        await api.del(`/api/ai/conversations/${del.dataset.delc}`);
        conversations = conversations.filter((c) => c.id !== del.dataset.delc);
        if (current === del.dataset.delc) openConversation(null); else drawConvs();
      } catch (err) { toastError(err); }
      return;
    }
    const item = e.target.closest('[data-open]');
    if (item) openConversation(item.dataset.open);
  });
  scroll.addEventListener('click', async (e) => {
    const p = e.target.closest('[data-prompt]');
    if (p) { send(p.dataset.prompt); return; }
    const c = e.target.closest('[data-copy]');
    if (c) {
      try { await navigator.clipboard.writeText(messages[Number(c.dataset.copy)].content); toast('Copied'); } catch { toast('Copy failed', 'error'); }
    }
  });

  const q = ctx.params.get('q');
  if (q) {
    history.replaceState(null, '', '#/ai');
    if (status.configured) send(q); else input.value = q;
  }
}

export const aiRoutes = {
  ai: { title: 'CampusMate AI', subtitle: 'Your academic assistant. It can answer questions and take care of tasks for you.', render: aiPage },
};
