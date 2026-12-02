// api.js — Gọi REST API kèm JWT / REST client with JWT
const TOKEN_KEY = 'bm_token';
const USER_KEY = 'bm_user';

// Cùng origin qua Nginx (/api -> backend) / same origin through the Nginx proxy
const API_BASE = window.BLUEMOON_API_BASE || '';

export const session = {
  token: () => localStorage.getItem(TOKEN_KEY),
  user: () => {
    try { return JSON.parse(localStorage.getItem(USER_KEY)); } catch { return null; }
  },
  save(loginRes) {
    localStorage.setItem(TOKEN_KEY, loginRes.token);
    localStorage.setItem(USER_KEY, JSON.stringify(loginRes.user));
  },
  setUser(user) {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  },
  clear() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

function headers(json = true) {
  const h = {};
  if (json) h['Content-Type'] = 'application/json';
  const t = session.token();
  if (t) h.Authorization = `Bearer ${t}`;
  return h;
}

async function handleError(res) {
  let message = `Lỗi ${res.status}`;
  let errors = [];
  try {
    const data = await res.json();
    if (data && data.message) message = data.message;
    if (data && Array.isArray(data.errors)) errors = data.errors;
  } catch { /* không phải JSON */ }
  if (res.status === 403 && /PASSWORD_CHANGE_REQUIRED/.test(message) && !location.pathname.endsWith('change-password.html')) {
    location.href = 'change-password.html';
  }
  if (res.status === 401 && !location.pathname.endsWith('login.html')) {
    session.clear();
    location.href = 'login.html?expired=1';
  }
  const err = new Error(message);
  err.status = res.status;
  err.errors = errors; // 422: [{field, code, message}] để hiện lỗi theo từng ô nhập
  throw err;
}

/** Gọi API JSON / call a JSON endpoint */
export async function api(path, { method = 'GET', body } = {}) {
  const multipart = typeof FormData !== 'undefined' && body instanceof FormData; // trình duyệt tự đặt boundary
  const res = await fetch(API_BASE + path, {
    method,
    headers: headers(body !== undefined && !multipart),
    body: body === undefined ? undefined : multipart ? body : JSON.stringify(body),
  });
  if (!res.ok) await handleError(res);
  if (res.status === 204) return null;
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

/** Tải file (Excel) có xác thực / authenticated file download */
export async function download(path, filename) {
  const res = await fetch(API_BASE + path, { headers: headers(false) });
  if (!res.ok) await handleError(res);
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

/** Mở tệp đính kèm (cần JWT) trong tab mới / open an authenticated attachment in a new tab */
export async function openFile(path) {
  const res = await fetch(API_BASE + path, { headers: headers(false) });
  if (!res.ok) await handleError(res);
  const url = URL.createObjectURL(await res.blob());
  window.open(url, '_blank', 'noopener');
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}

/** Tạo query string bỏ giá trị rỗng / build query string skipping empty values */
export function qs(params) {
  const p = Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== '');
  return p.length ? '?' + new URLSearchParams(p).toString() : '';
}
