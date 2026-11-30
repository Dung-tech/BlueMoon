// ui.js — Tiện ích giao diện dùng chung / shared UI helpers
import { changePassword, logout } from './auth.js';

export const $ = (sel, root = document) => root.querySelector(sel);

export function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

const moneyFmt = new Intl.NumberFormat('vi-VN');
export const money = (v) => (v === null || v === undefined ? '—' : moneyFmt.format(Math.round(Number(v))) + ' đ');
export const num = (v) => (v === null || v === undefined ? '—' : moneyFmt.format(Number(v)));

export function date(v) {
  if (!v) return '—';
  const [y, m, d] = String(v).slice(0, 10).split('-');
  return `${d}/${m}/${y}`;
}

/** Thời điểm UTC -> giờ địa phương / UTC timestamp to local time */
export function dateTime(v) {
  if (!v) return '—';
  const d = new Date(String(v).endsWith('Z') ? v : v + 'Z');
  return d.toLocaleString('vi-VN', { hour12: false });
}

export const LABELS = {
  KIOT: 'Ki-ốt', DICH_VU: 'Dịch vụ', CAN_HO: 'Căn hộ', PENTHOUSE: 'Penthouse',
  TRONG: 'Trống', DANG_O: 'Đang ở', CHO_THUE: 'Cho thuê',
  THUONG_TRU: 'Thường trú', TAM_TRU: 'Tạm trú', TAM_VANG: 'Tạm vắng',
  CHU_HO: 'Chủ hộ', VO_CHONG: 'Vợ/Chồng', CON: 'Con', BO_ME: 'Bố/Mẹ', ANH_CHI_EM: 'Anh/Chị/Em', NGUOI_THUE: 'Người thuê', KHAC: 'Khác',
  NAM: 'Nam', NU: 'Nữ',
  XE_MAY: 'Xe máy', O_TO: 'Ô tô',
  CHUA_NOP: 'Chưa nộp', NOP_MOT_PHAN: 'Nộp một phần', DA_NOP: 'Đã nộp',
  HANG_THANG: 'Hàng tháng', DONG_GOP: 'Đóng góp', MO: 'Đang mở', DONG: 'Đã đóng',
  QUAN_LY: 'Quản lý', GUI_XE: 'Gửi xe', DIEN: 'Điện', NUOC: 'Nước', INTERNET: 'Internet',
  THEO_M2: 'Theo m²', THEO_XE: 'Theo xe', THEO_CHI_SO: 'Theo chỉ số', CO_DINH: 'Cố định', TU_NGUYEN: 'Tự nguyện',
  TIEN_MAT: 'Tiền mặt', CHUYEN_KHOAN: 'Chuyển khoản', QR: 'QR',
  CHUNG: 'Chung', THU_PHI: 'Thu phí', KHAN_CAP: 'Khẩn cấp', SU_KIEN: 'Sự kiện',
  KY_THUAT: 'Kỹ thuật', VE_SINH: 'Vệ sinh', AN_NINH: 'An ninh',
  MOI: 'Mới', DANG_XU_LY: 'Đang xử lý', DA_XU_LY: 'Đã xử lý', TU_CHOI: 'Từ chối',
  ADMIN: 'Ban quản trị', RESIDENT: 'Cư dân',
};
export const label = (v) => LABELS[v] || v || '—';

const BADGE = {
  DA_NOP: 'ok', DA_XU_LY: 'ok', DANG_O: 'ok', MO: 'ok', THUONG_TRU: 'ok',
  NOP_MOT_PHAN: 'warn', DANG_XU_LY: 'warn', CHO_THUE: 'info', TAM_TRU: 'info', SU_KIEN: 'info',
  CHUA_NOP: 'bad', KHAN_CAP: 'bad', TU_CHOI: 'bad', TAM_VANG: 'warn', MOI: 'info', DONG: 'muted', TRONG: 'muted',
};
export const badge = (v) => `<span class="badge ${BADGE[v] || ''}">${esc(label(v))}</span>`;

export const options = (values, selected, withEmpty) =>
  (withEmpty ? `<option value="">${esc(withEmpty)}</option>` : '') +
  values.map((v) => {
    const [val, text] = Array.isArray(v) ? v : [v, label(v)];
    return `<option value="${esc(val)}" ${String(val) === String(selected ?? '') ? 'selected' : ''}>${esc(text)}</option>`;
  }).join('');

export function toast(message, type = 'ok') {
  let box = $('#toasts');
  if (!box) {
    box = document.createElement('div');
    box.id = 'toasts';
    document.body.appendChild(box);
  }
  const t = document.createElement('div');
  t.className = `toast ${type}`;
  t.textContent = message;
  box.appendChild(t);
  setTimeout(() => t.remove(), 3500);
}

/** Bảng dữ liệu / data table. columns: [{label, render(row)}] */
export function table(columns, rows, empty = 'Không có dữ liệu') {
  if (!rows || !rows.length) return `<div class="empty">${esc(empty)}</div>`;
  return `<div class="table-wrap"><table><thead><tr>${columns.map((c) => `<th class="${c.cls || ''}">${esc(c.label)}</th>`).join('')}</tr></thead>
    <tbody>${rows.map((r, i) => `<tr>${columns.map((c) => `<td class="${c.cls || ''}">${c.render(r, i)}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;
}

/**
 * Hộp thoại form. fields: [{name,label,type,value,options,required,step,min,max,full}]
 * Trả về Promise giá trị hoặc null nếu hủy / returns Promise of values or null.
 */
export function formModal(title, fields, { submitText = 'Lưu', onSubmit } = {}) {
  return new Promise((resolve) => {
    const overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.innerHTML = `<div class="modal" role="dialog" aria-modal="true">
      <div class="modal-head"><h3>${esc(title)}</h3><button class="icon-btn" data-close aria-label="Đóng">✕</button></div>
      <form class="form-grid">${fields.map(fieldHtml).join('')}
        <div class="form-actions full"><button type="button" class="btn ghost" data-close>Hủy</button>
        <button type="submit" class="btn primary">${esc(submitText)}</button></div>
        <div class="form-error full" hidden></div>
      </form></div>`;
    document.body.appendChild(overlay);
    const form = overlay.querySelector('form');
    const close = (v) => { overlay.remove(); resolve(v); };
    overlay.querySelectorAll('[data-close]').forEach((b) => b.addEventListener('click', () => close(null)));
    overlay.addEventListener('click', (e) => { if (e.target === overlay) close(null); });
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const values = {};
      for (const f of fields) {
        if (f.type === 'html') continue;
        const input = form.elements[f.name];
        let v = f.type === 'checkbox' ? input.checked : input.value.trim();
        if (v === '' && f.type !== 'checkbox') v = null;
        if (v !== null && f.type === 'number') v = Number(v);
        values[f.name] = v;
      }
      if (!onSubmit) return close(values);
      const btn = form.querySelector('[type=submit]');
      btn.disabled = true;
      try {
        const result = await onSubmit(values);
        close(result ?? values);
      } catch (err) {
        const box = form.querySelector('.form-error');
        box.hidden = false;
        box.textContent = err.message;
        btn.disabled = false;
      }
    });
    const first = form.querySelector('input,select,textarea');
    if (first) first.focus();
  });
}

function fieldHtml(f) {
  if (f.type === 'html') return `<div class="full">${f.html}</div>`;
  const req = f.required ? 'required' : '';
  const cls = f.full || f.type === 'textarea' ? 'full' : '';
  const v = f.value ?? '';
  let input;
  if (f.type === 'select') {
    input = `<select name="${f.name}" ${req}>${options(f.options, v, f.required ? null : (f.placeholder || '— Không chọn —'))}</select>`;
  } else if (f.type === 'textarea') {
    input = `<textarea name="${f.name}" rows="4" ${req}>${esc(v)}</textarea>`;
  } else if (f.type === 'checkbox') {
    return `<label class="check ${cls}"><input type="checkbox" name="${f.name}" ${v ? 'checked' : ''}> ${esc(f.label)}</label>`;
  } else {
    input = `<input name="${f.name}" type="${f.type || 'text'}" value="${esc(v)}" ${req}
      ${f.step ? `step="${f.step}"` : ''} ${f.min !== undefined ? `min="${f.min}"` : ''} ${f.max !== undefined ? `max="${f.max}"` : ''}
      ${f.placeholder ? `placeholder="${esc(f.placeholder)}"` : ''}>`;
  }
  return `<label class="field ${cls}"><span>${esc(f.label)}${f.required ? ' *' : ''}</span>${input}</label>`;
}

export function infoModal(title, html) {
  const overlay = document.createElement('div');
  overlay.className = 'modal-overlay';
  overlay.innerHTML = `<div class="modal wide"><div class="modal-head"><h3>${esc(title)}</h3>
    <button class="icon-btn" data-close aria-label="Đóng">✕</button></div><div class="modal-body">${html}</div></div>`;
  document.body.appendChild(overlay);
  const close = () => overlay.remove();
  overlay.querySelector('[data-close]').addEventListener('click', close);
  overlay.addEventListener('click', (e) => { if (e.target === overlay) close(); });
}

export async function confirmBox(message) {
  const r = await formModal('Xác nhận', [{ type: 'html', html: `<p>${esc(message)}</p>` }], { submitText: 'Đồng ý' });
  return r !== null;
}

/** Khung trang: sidebar + nội dung / app shell with sidebar navigation */
export function shell({ user, title, nav, onNavigate }) {
  document.body.innerHTML = `
  <div class="app">
    <aside class="sidebar" id="sidebar">
      <div class="brand"><span class="logo">🌙</span><div><strong>BlueMoon</strong><small>${esc(title)}</small></div></div>
      <nav>${nav.map((n) => `<a href="#${n.id}" data-view="${n.id}"><span>${n.icon}</span>${esc(n.label)}</a>`).join('')}</nav>
    </aside>
    <div class="main">
      <header class="topbar">
        <button class="icon-btn menu" id="menuBtn" aria-label="Menu">☰</button>
        <h1 id="viewTitle"></h1>
        <div class="user"><span>👤 ${esc(user.hoTen)} <small>(${esc(label(user.role))})</small></span>
          <button class="btn ghost sm" id="pwBtn">Đổi mật khẩu</button>
          <button class="btn ghost sm" id="logoutBtn">Đăng xuất</button></div>
      </header>
      <section id="view" class="view"></section>
    </div>
  </div>`;
  $('#logoutBtn').addEventListener('click', logout);
  $('#menuBtn').addEventListener('click', () => $('#sidebar').classList.toggle('open'));
  $('#pwBtn').addEventListener('click', () => formModal('Đổi mật khẩu', [
    { name: 'currentPassword', label: 'Mật khẩu hiện tại', type: 'password', required: true, full: true },
    { name: 'newPassword', label: 'Mật khẩu mới (≥ 8 ký tự)', type: 'password', required: true, full: true },
  ], { onSubmit: async (v) => { await changePassword(v.currentPassword, v.newPassword); toast('Đã đổi mật khẩu'); } }));

  const go = async () => {
    const id = (location.hash || '#' + nav[0].id).slice(1);
    const item = nav.find((n) => n.id === id) || nav[0];
    document.querySelectorAll('.sidebar a').forEach((a) => a.classList.toggle('active', a.dataset.view === item.id));
    $('#viewTitle').textContent = item.label;
    $('#sidebar').classList.remove('open');
    const view = $('#view');
    view.innerHTML = '<div class="loading">Đang tải…</div>';
    try {
      await onNavigate(item.id, view);
    } catch (err) {
      view.innerHTML = `<div class="empty error">⚠️ ${esc(err.message)}</div>`;
    }
  };
  window.addEventListener('hashchange', go);
  go();
}
