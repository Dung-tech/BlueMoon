// change-password.js — Bắt buộc đổi mật khẩu tạm ở lần đăng nhập đầu / forced first-login password change
import { session } from './api.js';
import { changePassword, homeFor, logout } from './auth.js';
import { icon } from './icons.js';

const user = session.user();
if (!session.token() || !user) {
  location.replace('login.html');
} else if (!user.mustChangePassword) {
  location.replace(homeFor(user));
}

document.getElementById('logo').innerHTML = icon('moon', 22);
document.getElementById('who').textContent = user ? (user.soCan ? 'Căn hộ ' + user.soCan + ' · ' : '') + user.hoTen : '';
document.getElementById('lead').innerHTML = icon('info', 18) + '<span>Bạn đang dùng mật khẩu tạm do Ban quản trị cấp. Vì lý do bảo mật, hãy đặt mật khẩu mới trước khi sử dụng hệ thống.</span>';
document.getElementById('pwLogout').addEventListener('click', (e) => { e.preventDefault(); logout(); });

const form = document.getElementById('pwForm');
const err = document.getElementById('pwError');
form.addEventListener('submit', async (e) => {
  e.preventDefault();
  err.hidden = true;
  const fail = (m) => { err.hidden = false; err.textContent = m; };
  if (form.next.value.length < 8) return fail('Mật khẩu mới phải có ít nhất 8 ký tự');
  if (form.next.value !== form.again.value) return fail('Hai lần nhập mật khẩu mới không khớp');
  if (form.next.value === form.current.value) return fail('Mật khẩu mới phải khác mật khẩu tạm');
  const btn = form.querySelector('button[type=submit]');
  btn.disabled = true;
  try {
    await changePassword(form.current.value, form.next.value);
    session.setUser({ ...user, mustChangePassword: false });
    location.href = homeFor({ ...user, mustChangePassword: false });
  } catch (ex) {
    fail(ex.message || 'Không đổi được mật khẩu');
    btn.disabled = false;
  }
});
