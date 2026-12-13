// Reusable API client built on fetch(). Every page uses this; no fetch logic is repeated.
let csrfToken = null;

export class ApiError extends Error {
  constructor(status, message, errors = []) {
    super(message);
    this.status = status;
    this.errors = errors;
  }
}

export function setCsrf(token) { csrfToken = token; }

async function request(method, path, body) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (method !== 'GET' && csrfToken) headers['X-CSRF-Token'] = csrfToken;
  let res;
  try {
    res = await fetch(path, { method, headers, credentials: 'same-origin', body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (e) {
    throw new ApiError(0, 'Cannot reach the server. Is CampusMate running?');
  }
  if (res.status === 401 && !path.startsWith('/api/auth/login')) {
    window.location.href = '/';
    throw new ApiError(401, 'Please sign in');
  }
  const text = await res.text();
  let json = null;
  if (text) {
    try { json = JSON.parse(text); } catch { json = null; }
  }
  if (!res.ok || (json && json.success === false)) {
    throw new ApiError(res.status, (json && json.message) || `Request failed (${res.status})`, (json && json.errors) || []);
  }
  return json ? json : { success: true, data: null, message: '' };
}

export const api = {
  /** Returns only the data part of the response. */
  get: async (path) => (await request('GET', path)).data,
  post: (path, body = {}) => request('POST', path, body),
  put: (path, body = {}) => request('PUT', path, body),
  del: (path) => request('DELETE', path),
  /** Downloads a file (e.g. CSV export) using the logged-in session. */
  async download(path) {
    const res = await fetch(path, { credentials: 'same-origin' });
    if (!res.ok) throw new ApiError(res.status, 'Download failed');
    const blob = await res.blob();
    const name = (res.headers.get('Content-Disposition') || '').match(/filename="([^"]+)"/)?.[1] || 'export.csv';
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = name;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
  },
};
