// login.js — Trang đăng nhập / Login page
import { session } from './api.js';
import { login, homeFor } from './auth.js';

const form = document.getElementById('loginForm');
const err = document.getElementById('loginError');

if (session.token() && session.user()) {
  location.replace(homeFor(session.user()));
}
if (new URLSearchParams(location.search).has('expired')) {
  err.hidden = false;
  err.textContent = 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.';
}

// Nút điền nhanh tài khoản demo / demo quick-fill buttons
document.querySelectorAll('[data-demo]').forEach((b) => b.addEventListener('click', () => {
  const [u, p] = b.dataset.demo.split('|');
  form.username.value = u;
  form.password.value = p;
  form.username.focus();
}));

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  err.hidden = true;
  const btn = form.querySelector('button[type=submit]');
  btn.disabled = true;
  btn.textContent = 'Đang đăng nhập…';
  try {
    const user = await login(form.username.value.trim(), form.password.value);
    location.href = homeFor(user);
  } catch (ex) {
    err.hidden = false;
    err.textContent = ex.message || 'Đăng nhập thất bại';
    btn.disabled = false;
    btn.textContent = 'Đăng nhập';
  }
});
