// Login page logic.
import { api, ApiError } from './api.js';

const form = document.getElementById('login-form');
const errorBox = document.getElementById('login-error');
const button = document.getElementById('login-btn');

// Show any OAuth redirect error.
const urlError = new URLSearchParams(window.location.search).get('error');
if (urlError) showError(urlError);

// Already signed in? Go straight to the app.
fetch('/api/auth/me', { credentials: 'same-origin' }).then((r) => { if (r.ok) window.location.href = '/app'; });

document.querySelectorAll('[data-demo]').forEach((b) => b.addEventListener('click', () => {
  const [u, p] = b.dataset.demo.split(':');
  form.username.value = u;
  form.password.value = p;
  form.password.focus();
}));

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  errorBox.classList.add('hidden');
  const username = form.username.value.trim();
  const password = form.password.value;
  if (!username || !password) {
    showError('Enter your username and password.');
    return;
  }
  button.disabled = true;
  button.textContent = 'Signing in…';
  try {
    await api.post('/api/auth/login', { username, password });
    window.location.href = '/app';
  } catch (err) {
    showError(err instanceof ApiError ? err.message : 'Sign in failed.');
    button.disabled = false;
    button.textContent = 'Sign in';
  }
});

function showError(msg) {
  errorBox.textContent = msg;
  errorBox.classList.remove('hidden');
}
