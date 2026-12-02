// auth.js — Đăng nhập, bảo vệ trang theo vai trò / login and role-based page guard
import { api, session } from './api.js';

export async function login(username, password) {
  const res = await api('/api/auth/login', { method: 'POST', body: { username, password } });
  session.save(res);
  return res.user;
}

export function homeFor(user) {
  if (user && user.mustChangePassword) return 'change-password.html';
  return user && user.role === 'ADMIN' ? 'admin.html' : 'resident.html';
}

/** Chặn trang nếu chưa đăng nhập / sai vai trò; trả về user. Guard a page by role. */
export function requireRole(...roles) {
  const user = session.user();
  if (!session.token() || !user) {
    location.replace('login.html');
    return null;
  }
  if (user.mustChangePassword) {
    location.replace('change-password.html');
    return null;
  }
  if (roles.length && !roles.includes(user.role)) {
    location.replace(homeFor(user));
    return null;
  }
  return user;
}

export function logout() {
  session.clear();
  location.href = 'login.html';
}

export async function changePassword(currentPassword, newPassword) {
  return api('/api/auth/change-password', { method: 'POST', body: { currentPassword, newPassword } });
}
