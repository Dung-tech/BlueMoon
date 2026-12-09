// ui.js — Tiện ích giao diện dùng chung / shared UI helpers
import { changePassword, logout } from './auth.js';
import { icon } from './icons.js';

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
  CHO_DUYET: 'Chờ duyệt', DA_DUYET: 'Đã duyệt', DA_HUY: 'Đã rút lại',
  DANG_KY_MOI: 'Đăng ký mới', GIA_HAN: 'Gia hạn', HUY: 'Hủy đăng ký',
  TRONG_CAN_HO: 'Trong căn hộ', HANH_LANG: 'Hành lang', THANG_MAY: 'Thang máy', HAM_XE: 'Hầm xe', SANH_CHUNG: 'Sảnh / khu chung',
  KHONG_NO: 'Không còn nợ', BAO_LUU_NO: 'Bảo lưu công nợ',
  HET_THOI_HAN_LUU_TRU: 'Hết thời hạn lưu trữ', YEU_CAU_NGHI_DINH_13: 'Yêu cầu theo NĐ 13/2023',
};
export const label = (v) => LABELS[v] || v || '—';

const BADGE = {
  DA_NOP: 'ok', DA_XU_LY: 'ok', DANG_O: 'ok', MO: 'ok', THUONG_TRU: 'ok',
  NOP_MOT_PHAN: 'warn', DANG_XU_LY: 'warn', CHO_THUE: 'info', TAM_TRU: 'info', SU_KIEN: 'info',
  CHUA_NOP: 'bad', KHAN_CAP: 'bad', TU_CHOI: 'bad', CHO_DUYET: 'warn', DA_DUYET: 'ok', DA_HUY: 'muted', TAM_VANG: 'warn', MOI: 'info', DONG: 'muted', TRONG: 'muted',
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
export function table(columns, rows, empty = 'Không có dữ liệu', { pageSize = 25 } = {}) {
  if (!rows || !rows.length) return `<div class="empty">${esc(empty)}</div>`;
  return paged(rows, pageSize, (part) => `<div class="table-wrap"><table><thead><tr>${columns.map((c) => `<th class="${c.cls || ''}">${esc(c.label)}</th>`).join('')}</tr></thead>
    <tbody>${part.map((r, i) => `<tr>${columns.map((c) => `<td class="${c.cls || ''}">${c.render(r, i)}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`);
}

/** Danh sách thẻ/accordion có "Hiện thêm" (không thả nổi cả danh sách dài) / card list with "show more" */
export function pagedList(items, renderItem, { empty = 'Không có dữ liệu', pageSize = 10 } = {}) {
  if (!items || !items.length) return `<div class="empty">${esc(empty)}</div>`;
  return paged(items, pageSize, (part) => `<div class="list">${part.map(renderItem).join('')}</div>`);
}

// Phân trang phía trình duyệt: hiển thị từng đợt, "Hiện thêm" / "Hiện tất cả" / client-side paging
const PAGED = new Map();
let pagedSeq = 0;
function pagedInner(id) {
  const p = PAGED.get(id);
  const left = p.items.length - p.shown;
  return p.render(p.items.slice(0, p.shown)) + `<div class="table-more"><span>${left > 0 ? `Hiển thị ${p.shown} / ${p.items.length}` : `Đã hiển thị tất cả ${p.items.length}`}</span>
    ${left > 0 ? `<button type="button" class="btn ghost sm" data-more="${id}">Hiện thêm ${Math.min(p.size, left)}</button>
    <button type="button" class="btn ghost sm" data-more="${id}" data-all="1">Hiện tất cả</button>` : ''}</div>`;
}
export function paged(items, size, render) {
  if (items.length <= size) return render(items);
  if (PAGED.size > 80) PAGED.delete(PAGED.keys().next().value);
  const id = 'pg' + (++pagedSeq);
  PAGED.set(id, { items, size, shown: size, render });
  return `<div class="paged" id="${id}">${pagedInner(id)}</div>`;
}
document.addEventListener('click', (e) => {
  const b = e.target.closest('[data-more]');
  if (!b) return;
  const id = b.dataset.more;
  const p = PAGED.get(id);
  const el = document.getElementById(id);
  if (!p || !el) return;
  p.shown = b.dataset.all ? p.items.length : Math.min(p.items.length, p.shown + p.size);
  el.innerHTML = pagedInner(id);
});

/**
 * Hộp thoại form. fields: [{name,label,type,value,options,required,step,min,max,full}]
 * Trả về Promise giá trị hoặc null nếu hủy / returns Promise of values or null.
 */
export function formModal(title, fields, { submitText = 'Lưu', onSubmit, wide = false } = {}) {
  return new Promise((resolve) => {
    const overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.innerHTML = `<div class="modal ${wide ? 'wide' : ''}" role="dialog" aria-modal="true">
      <div class="modal-head"><h3>${esc(title)}</h3><button class="icon-btn" data-close aria-label="Đóng">${icon('x')}</button></div>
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
        if (f.type === 'file') { values[f.name] = input.files[0] || null; continue; }
        let v = f.type === 'checkbox' ? input.checked : input.value.trim();
        if (v === '' && f.type !== 'checkbox') v = null;
        if (v !== null && f.type === 'number') v = Number(v);
        values[f.name] = v;
      }
      if (!onSubmit) return close(values);
      const btn = form.querySelector('[type=submit]');
      btn.disabled = true;
      clearFieldErrors(form);
      try {
        const result = await onSubmit(values);
        close(result ?? values);
      } catch (err) {
        const box = form.querySelector('.form-error');
        box.hidden = false;
        box.textContent = showFieldErrors(form, err) ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : err.message;
        btn.disabled = false;
      }
    });
    const first = form.querySelector('input,select,textarea');
    if (first) first.focus();
  });
}

/** Xóa lỗi theo ô / clear inline field errors */
export function clearFieldErrors(form) {
  form.querySelectorAll('.field-err').forEach((e) => e.remove());
  form.querySelectorAll('[aria-invalid]').forEach((e) => e.removeAttribute('aria-invalid'));
  form.querySelectorAll('.has-err').forEach((e) => e.classList.remove('has-err'));
}

/**
 * Hiện lỗi 422 {errors:[{field,message}]} ngay dưới từng ô [data-field].
 * Trả true nếu có ít nhất một lỗi gắn được vào ô / returns true if any error was attached to a field.
 */
export function showFieldErrors(form, err) {
  clearFieldErrors(form);
  let shown = 0;
  let first = null;
  for (const e of (err && err.errors) || []) {
    const wrap = form.querySelector(`[data-field="${e.field}"]`);
    if (!wrap) continue;
    const msg = document.createElement('em');
    msg.className = 'field-err';
    msg.setAttribute('role', 'alert');
    msg.textContent = e.message;
    wrap.appendChild(msg);
    wrap.classList.add('has-err');
    const input = wrap.querySelector('input,select,textarea');
    if (input) { input.setAttribute('aria-invalid', 'true'); first = first || input; }
    shown++;
  }
  if (first) first.focus();
  return shown > 0;
}

export function fieldHtml(f) {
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
    return `<label class="check ${cls}" data-field="${f.name}"><input type="checkbox" name="${f.name}" ${v ? 'checked' : ''}> ${esc(f.label)}</label>`;
  } else if (f.type === 'file') {
    input = `<input name="${f.name}" type="file" ${f.accept ? `accept="${f.accept}"` : ''} ${req}>`;
  } else {
    input = `<input name="${f.name}" type="${f.type || 'text'}" value="${esc(v)}" ${req}
      ${f.step ? `step="${f.step}"` : ''} ${f.min !== undefined ? `min="${f.min}"` : ''} ${f.max !== undefined ? `max="${f.max}"` : ''}
      ${f.placeholder ? `placeholder="${esc(f.placeholder)}"` : ''}>`;
  }
  return `<label class="field ${cls}" data-field="${f.name}"><span>${esc(f.label)}${f.required ? ' *' : ''}</span>${input}${f.hint ? `<small class="field-hint">${esc(f.hint)}</small>` : ''}</label>`;
}

export function infoModal(title, html) {
  const overlay = document.createElement('div');
  overlay.className = 'modal-overlay';
  overlay.innerHTML = `<div class="modal wide"><div class="modal-head"><h3>${esc(title)}</h3>
    <button class="icon-btn" data-close aria-label="Đóng">${icon('x')}</button></div><div class="modal-body">${html}</div></div>`;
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
  const accountName = user.hoTen || label(user.role);
  const accountContext = user.soCan ? 'Căn ' + user.soCan : label(user.role);
  document.body.innerHTML = `
  <div class="workspace">
    <aside class="workspace-sidebar" id="sidebar">
      <div class="workspace-brand">
        <span class="workspace-logo">${icon('moon', 22)}</span>
        <div><strong>BlueMoon</strong><small>${esc(title)}</small></div>
        <button class="icon-btn workspace-close" id="navClose" type="button" aria-label="Đóng điều hướng">${icon('x', 20)}</button>
      </div>
      <nav class="workspace-nav" aria-label="Điều hướng chính">
        ${nav.map((item) => `
          ${item.group ? `<h2>${esc(item.group)}</h2>` : ''}
          <a href="#${item.id}" data-view="${item.id}">${item.icon}<span>${esc(item.label)}</span></a>`).join('')}
      </nav>
    </aside>
    <div class="workspace-backdrop" id="navBackdrop" aria-hidden="true" hidden></div>
    <main class="workspace-main">
      <a class="workspace-skip" href="#view">Đến nội dung chính</a>
      <header class="workspace-bar">
        <div class="workspace-bar-inner">
          <button class="icon-btn workspace-menu" id="menuBtn" type="button" aria-label="Mở điều hướng" aria-controls="sidebar" aria-expanded="false">
            <span class="workspace-menu-icon" aria-hidden="true"></span>
          </button>
          <div class="workspace-heading">
            <span class="workspace-view-icon" id="viewIcon" aria-hidden="true"></span>
            <h1 id="viewTitle"></h1>
          </div>
          <div class="workspace-actions">
            <button class="theme-toggle" type="button" data-theme-toggle></button>
            <details class="workspace-account" id="accountMenu">
              <summary aria-label="Tài khoản ${esc(accountName)}">
                <span class="workspace-avatar">${icon('user', 17)}</span>
                <span class="workspace-account-name"><strong>${esc(accountName)}</strong><small>${esc(accountContext)}</small></span>
                ${icon('chevron', 14, 'workspace-account-arrow')}
              </summary>
              <div class="workspace-account-panel">
                <div class="workspace-account-caption"><strong>${esc(accountName)}</strong><small>${esc(accountContext)}</small></div>
                <button type="button" id="pwBtn">${icon('lock', 16)} Đổi mật khẩu</button>
                <button type="button" id="logoutBtn">${icon('logout', 16)} Đăng xuất</button>
              </div>
            </details>
          </div>
        </div>
      </header>
      <section id="view" class="view workspace-view" tabindex="-1" aria-labelledby="viewTitle"></section>
    </main>
  </div>`;
  const sidebar = $('#sidebar');
  const menuButton = $('#menuBtn');
  const main = $('.workspace-main');
  const backdrop = $('#navBackdrop');
  const accountMenu = $('#accountMenu');
  const view = $('#view');
  const narrowScreen = window.matchMedia('(max-width: 820px)');

  const setNavigationOpen = (open, returnFocus = false) => {
    sidebar.classList.toggle('open', open);
    menuButton.setAttribute('aria-expanded', String(open));
    backdrop.hidden = !open;
    main.inert = open;
    if (open) {
      accountMenu.open = false;
      $('#navClose').focus();
    } else if (returnFocus) {
      menuButton.focus();
    }
  };

  menuButton.addEventListener('click', () => setNavigationOpen(true));
  $('#navClose').addEventListener('click', () => setNavigationOpen(false, true));
  backdrop.addEventListener('click', () => setNavigationOpen(false, true));
  narrowScreen.addEventListener('change', () => setNavigationOpen(false));
  sidebar.addEventListener('click', (event) => {
    if (sidebar.classList.contains('open') && event.target.closest('[data-view]')) {
      setNavigationOpen(false);
      view.focus();
    }
  });
  $('.workspace-skip').addEventListener('click', (event) => {
    event.preventDefault();
    view.focus();
  });

  document.addEventListener('click', (event) => {
    if (accountMenu.open && !accountMenu.contains(event.target)) accountMenu.open = false;
  });
  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape') return;
    if (sidebar.classList.contains('open')) setNavigationOpen(false, true);
    if (accountMenu.open) {
      accountMenu.open = false;
      accountMenu.querySelector('summary').focus();
    }
  });

  $('#logoutBtn').addEventListener('click', logout);
  $('#pwBtn').addEventListener('click', async () => {
    accountMenu.open = false;
    await formModal('Đổi mật khẩu', [
      { name: 'currentPassword', label: 'Mật khẩu hiện tại', type: 'password', required: true, full: true },
      { name: 'newPassword', label: 'Mật khẩu mới (≥ 8 ký tự)', type: 'password', required: true, full: true },
    ], { onSubmit: async (v) => { await changePassword(v.currentPassword, v.newPassword); toast('Đã đổi mật khẩu'); } });
    accountMenu.querySelector('summary').focus();
  });

  const go = async () => {
    const { id, params } = parseHash(nav[0].id);
    const item = nav.find((n) => n.id === id) || nav[0];
    sidebar.querySelectorAll('[data-view]').forEach((anchor) => {
      if (anchor.dataset.view === item.id) anchor.setAttribute('aria-current', 'page');
      else anchor.removeAttribute('aria-current');
    });
    $('#viewTitle').textContent = item.label;
    $('#viewIcon').innerHTML = item.icon;
    setNavigationOpen(false);
    view.innerHTML = '<div class="loading" role="status">Đang tải…</div>';
    try {
      await onNavigate(item.id, view, id === item.id ? params : {});
    } catch (err) {
      view.innerHTML = `<div class="empty error">⚠️ ${esc(err.message)}</div>`;
    }
  };
  window.addEventListener('hashchange', go);
  go();
}

/** Thẻ chỉ số dùng chung cho tổng quan và cổng cư dân. */
export function metricCard({ title, value, detail, iconName, tone = '', href }) {
  const tag = href ? 'a' : 'div';
  return `<${tag} class="stat metric-stat ${tone}${href ? ' link' : ''}"${href ? ` href="${esc(href)}"` : ''}>
    <div class="metric-top"><span class="metric-icon">${icon(iconName, 19)}</span>${href ? icon('chevron', 16, 'metric-arrow') : ''}</div>
    <span class="metric-label">${esc(title)}</span>
    <strong>${esc(value)}</strong>
    <small>${esc(detail)}</small>
  </${tag}>`;
}

// ---------- Định tuyến hash có tham số, nhóm dữ liệu / hash routing with params, grouping ----------
/** "#invoices?trangThai=CON_NO" -> { id: 'invoices', params: { trangThai: 'CON_NO' } } */
export function parseHash(defaultId) {
  const raw = (location.hash || '#' + defaultId).slice(1);
  const [id, query = ''] = raw.split('?');
  return { id: id || defaultId, params: Object.fromEntries(new URLSearchParams(query)) };
}

/** Tạo liên kết nội bộ có tham số lọc / build an in-app link with filter params */
export function link(id, params = {}) {
  const q = new URLSearchParams(Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== '')).toString();
  return '#' + id + (q ? '?' + q : '');
}

/** Nhóm theo khóa, giữ thứ tự xuất hiện / group by key, keeping first-seen order -> [[key, items]] */
export function groupBy(list, keyFn) {
  const m = new Map();
  for (const x of list) {
    const k = keyFn(x);
    if (!m.has(k)) m.set(k, []);
    m.get(k).push(x);
  }
  return [...m.entries()];
}

export const toggleAll = (root, open) => root.querySelectorAll('details.acc').forEach((d) => { d.open = open; });

/** Nhóm khoản thu hiển thị trên hóa đơn / fee groups shown on invoices */
export const FEE_GROUPS = [
  { key: 'quanly', title: 'Phí quản lý & dịch vụ chung cư', loai: ['QUAN_LY', 'DICH_VU'] },
  { key: 'xe', title: 'Phí gửi xe', loai: ['GUI_XE'] },
  { key: 'tienich', title: 'Tiền điện, nước, internet', loai: ['DIEN', 'NUOC', 'INTERNET'] },
  { key: 'quy', title: 'Quỹ hỗ trợ người nghèo & đóng góp', loai: ['DONG_GOP'] },
];

/** Dòng hóa đơn gom theo nhóm khoản thu, có tạm tính từng nhóm / invoice lines grouped with subtotals */
export function groupedLines(lines = []) {
  if (!lines.length) return '<div class="empty">Chưa có khoản nào</div>';
  const buckets = FEE_GROUPS.map((g) => ({ ...g, items: [] }));
  const other = { key: 'khac', title: 'Khoản khác', loai: [], items: [] };
  for (const l of lines) (buckets.find((g) => g.loai.includes(l.loai)) || other).items.push(l);
  return [...buckets, other].filter((g) => g.items.length).map((g) => {
    const sub = g.items.reduce((sum, l) => sum + Number(l.thanhTien), 0);
    return `<section class="fee-group"><header><h4>${esc(g.title)}</h4><b>${money(sub)}</b></header>${table([
      { label: 'Khoản thu', render: (r) => `${esc(r.khoanThu)}${r.moTa ? `<br><small>${esc(r.moTa)}</small>` : ''}` },
      { label: 'Số lượng', cls: 'num', render: (r) => num(r.soLuong) },
      { label: 'Đơn giá', cls: 'num', render: (r) => money(r.donGia) },
      { label: 'Thành tiền', cls: 'num', render: (r) => money(r.thanhTien) },
    ], g.items)}</section>`;
  }).join('');
}

// ---------- Mật khẩu tạm hiển thị một lần / one-time temporary credentials ----------
/** Hiển thị tên đăng nhập + mật khẩu tạm; chỉ đóng bằng nút (tránh lỡ tay mất mật khẩu). */
export function credentialModal({ title = 'Tài khoản đã sẵn sàng', soCan, hoTen, username, password }) {
  return new Promise((resolve) => {
    const overlay = document.createElement('div');
    overlay.className = 'modal-overlay';
    overlay.innerHTML = `<div class="modal" role="dialog" aria-modal="true">
      <div class="modal-head"><h3>${esc(title)}</h3></div>
      <p class="hint">${soCan ? 'Căn hộ <strong>' + esc(soCan) + '</strong>' : ''}${hoTen ? ' · Chủ hộ <strong>' + esc(hoTen) + '</strong>' : ''}</p>
      <div class="cred"><dl>
        <dt>Tên đăng nhập</dt><dd id="crUser">${esc(username)}</dd><button type="button" class="btn ghost sm" data-copy="crUser">${icon('copy', 14)} Chép</button>
        <dt>Mật khẩu tạm</dt><dd id="crPass">${esc(password)}</dd><button type="button" class="btn ghost sm" data-copy="crPass">${icon('copy', 14)} Chép</button>
      </dl>
      <p class="warn-line">${icon('info', 18)}<span>Mật khẩu này chỉ hiển thị MỘT LẦN. Hãy gửi cho chủ hộ ngay; hệ thống sẽ bắt chủ hộ đổi mật khẩu ở lần đăng nhập đầu tiên.</span></p></div>
      <div class="form-actions"><button type="button" class="btn primary" data-done>${icon('check', 16)} Đã ghi lại, đóng</button></div></div>`;
    document.body.appendChild(overlay);
    overlay.querySelectorAll('[data-copy]').forEach((b) => b.addEventListener('click', async () => {
      const text = overlay.querySelector('#' + b.dataset.copy).textContent;
      try { await navigator.clipboard.writeText(text); toast('Đã sao chép'); } catch { toast('Không sao chép được, hãy chọn và chép thủ công', 'bad'); }
    }));
    overlay.querySelector('[data-done]').addEventListener('click', () => { overlay.remove(); resolve(true); });
    overlay.querySelector('[data-done]').focus();
  });
}
