// admin.js — Giao diện Ban quản trị / Admin console
import { api, download, openFile, qs } from './api.js';
import { requireRole } from './auth.js';
import { $, esc, money, num, date, dateTime, label, badge, options, table, toast, formModal, infoModal, confirmBox, shell, link, groupBy, groupedLines, toggleAll, credentialModal } from './ui.js';
import { icon } from './icons.js';
import { mountExplorer } from './explorer.js';
import { mountRequestQueue } from './vehicle-requests.js';

const user = requireRole('ADMIN');

const NAV = [
  { id: 'overview', label: 'Tổng quan', icon: icon('dashboard') },
  { id: 'apartments', label: 'Căn hộ', icon: icon('building') },
  { id: 'people', label: 'Cư dân & Cư trú', icon: icon('users') },
  { id: 'fees', label: 'Khoản thu & Đợt thu', icon: icon('receipt') },
  { id: 'invoices', label: 'Hóa đơn & Thanh toán', icon: icon('card') },
  { id: 'vehicles', label: 'Phương tiện & Tiện ích', icon: icon('car') },
  { id: 'notifications', label: 'Thông báo', icon: icon('bell') },
  { id: 'feedback', label: 'Phản ánh', icon: icon('megaphone') },
  { id: 'rules', label: 'Nội quy', icon: icon('book') },
];

// Bộ nhớ đệm danh sách chọn / cached lookups for select boxes
const cache = {};
async function lookup(key, path, ttl = false) {
  if (!cache[key] || ttl) cache[key] = await api(path);
  return cache[key];
}
const invalidate = (...keys) => keys.forEach((k) => delete cache[k]);
const apartmentOptions = async () => (await lookup('apartments', '/api/admin/apartments')).map((c) => [c.id, `${c.soCan} (tầng ${c.tang})`]);
const residentOptions = async () => (await lookup('residents', '/api/admin/residents')).map((r) => [r.id, `${r.hoTen}${r.cccd ? ' — ' + r.cccd : ''}`]);
const periodOptions = async () => (await lookup('periods', '/api/admin/periods')).map((d) => [d.id, `${d.ten} (${label(d.trangThai)})`]);

const actions = (...btns) => `<div class="row-actions">${btns.join('')}</div>`;
const btn = (act, id, text, cls = 'ghost') => `<button class="btn ${cls} sm" data-act="${act}" data-id="${id}">${text}</button>`;

function bind(view, handlers) {
  view.onclick = async (e) => {
    const b = e.target.closest('[data-act]');
    if (!b || !handlers[b.dataset.act]) return;
    try {
      await handlers[b.dataset.act](b.dataset.id, b);
    } catch (err) {
      toast(err.message, 'bad');
    }
  };
}

function tabs(view, items, active, onChange) {
  const bar = `<div class="tabs">${items.map(([id, text]) => `<button class="tab ${id === active ? 'active' : ''}" data-tab="${id}">${text}</button>`).join('')}</div>`;
  view.innerHTML = bar + '<div id="tabBody"></div>';
  view.querySelectorAll('[data-tab]').forEach((t) => t.addEventListener('click', () => onChange(t.dataset.tab)));
  return $('#tabBody', view);
}

// ======================= Tổng quan / Overview =======================
async function overview(view) {
  const s = await api('/api/admin/stats/overview');
  const card = (t, v, sub = '', cls = '', href = '') => `<a class="stat link ${cls}" href="${href}" title="Bấm để xem chi tiết"><i class="go">›</i><span>${t}</span><strong>${v}</strong><small>${sub}</small></a>`;
  const maxFee = Math.max(1, ...s.theoKhoanThu.map((k) => Number(k.tongTien)));
  view.innerHTML = `
    <div class="stats">
      ${card('Căn hộ', num(s.tongCanHo), `${s.canHoDangO} đang ở · ${s.canHoChoThue} cho thuê · ${s.canHoTrong} trống`, '', link('apartments'))}
      ${card('Cư dân đang cư trú', num(s.tongCuDan), `${s.tamTru} tạm trú · ${s.tamVang} tạm vắng`, '', link('people'))}
      ${card('Phương tiện', num(s.xeMay + s.oTo), `${s.xeMay} xe máy · ${s.oTo} ô tô`, '', link('vehicles'))}
      ${card('Phản ánh cần xử lý', num(s.phanAnhMoi + s.phanAnhDangXuLy), `${s.phanAnhMoi} mới · ${s.phanAnhDangXuLy} đang xử lý`, s.phanAnhMoi ? 'warn' : '', link('feedback', { trangThai: 'CAN_XU_LY' }))}
      ${card('Tổng phải thu', money(s.tongPhaiThu), `${s.tongHoaDon} hóa đơn`, '', link('invoices'))}
      ${card('Đã thu', money(s.tongDaThu), `Tỷ lệ thu ${s.tyLeThu}%`, 'ok', link('invoices', { tab: 'payments' }))}
      ${card('Còn nợ', money(s.tongConNo), `${s.hoaDonChuaNop} chưa nộp · ${s.hoaDonNopMotPhan} nộp một phần`, 'bad', link('invoices', { trangThai: 'CON_NO' }))}
      ${card('Hóa đơn đã nộp đủ', num(s.hoaDonDaNop), `trên ${s.tongHoaDon} hóa đơn`, '', link('invoices', { trangThai: 'DA_NOP' }))}
    </div>
    <div class="grid-2">
      <div class="card"><h3>Tình hình thu theo đợt</h3>
        ${table([
          { label: 'Đợt thu', render: (r) => `<strong>${esc(r.ten)}</strong><br><small>${esc(r.maDot)}</small>` },
          { label: 'Hộ đã nộp', render: (r) => `${r.soHoDaNop}/${r.soHoaDon}` },
          { label: 'Phải thu', cls: 'num', render: (r) => money(r.tongPhaiThu) },
          { label: 'Đã thu', cls: 'num', render: (r) => money(r.tongDaThu) },
          { label: 'Tiến độ', render: (r) => { const p = Number(r.tongPhaiThu) ? Math.round((r.tongDaThu / r.tongPhaiThu) * 100) : 0; return `<div class="progress"><i style="width:${p}%"></i></div><small>${p}%</small>`; } },
        ], s.theoDotThu, 'Chưa có hóa đơn')}
      </div>
      <div class="card"><h3>Cơ cấu theo khoản thu</h3>
        <div class="bars">${s.theoKhoanThu.map((k) => `<div class="bar-row"><span>${esc(k.khoanThu)}</span>
          <div class="bar"><i style="width:${(Number(k.tongTien) / maxFee) * 100}%"></i></div><b>${money(k.tongTien)}</b></div>`).join('') || '<div class="empty">Chưa có dữ liệu</div>'}</div>
      </div>
    </div>`;
}

// ======================= Căn hộ / Apartments =======================
const LOAI_CAN = ['KIOT', 'DICH_VU', 'CAN_HO', 'PENTHOUSE'];
const TT_CAN = ['TRONG', 'DANG_O', 'CHO_THUE'];

async function apartments(view, filter = {}) {
  const rows = await api('/api/admin/apartments' + qs(filter));
  view.innerHTML = `
    <div class="toolbar">
      <input id="fQ" placeholder="Tìm số căn…" value="${esc(filter.q || '')}">
      <select id="fTang">${options(Array.from({ length: 30 }, (_, i) => [i + 1, 'Tầng ' + (i + 1)]), filter.tang, 'Tất cả tầng')}</select>
      <select id="fLoai">${options(LOAI_CAN, filter.loaiCan, 'Tất cả loại')}</select>
      <select id="fTT">${options(TT_CAN, filter.trangThai, 'Mọi trạng thái')}</select>
      <button class="btn ghost" id="fGo">Lọc</button>
      <span class="spacer"></span>
      <button class="btn primary" data-act="add">+ Thêm căn hộ</button>
    </div>
    <p class="hint">Cấu trúc BlueMoon: tầng 1 ki-ốt · tầng 2–5 dịch vụ/kỹ thuật · tầng 6–29 căn hộ · tầng 30 penthouse. Đang hiển thị <b>${rows.length}</b> căn.</p>
    ${table([
      { label: 'Số căn', render: (r) => `<strong>${esc(r.soCan)}</strong>` },
      { label: 'Tầng', render: (r) => r.tang },
      { label: 'Loại', render: (r) => label(r.loaiCan) },
      { label: 'Diện tích', cls: 'num', render: (r) => `${num(r.dienTich)} m²` },
      { label: 'Trạng thái', render: (r) => badge(r.trangThai) },
      { label: 'Ghi chú', render: (r) => esc(r.ghiChu || '') },
      { label: '', render: (r) => actions(btn('view', r.id, 'Chi tiết'), btn('edit', r.id, 'Sửa'), btn('del', r.id, 'Xóa', 'danger')) },
    ], rows)}`;
  const reload = () => apartments(view, {
    q: $('#fQ').value.trim(), tang: $('#fTang').value, loaiCan: $('#fLoai').value, trangThai: $('#fTT').value,
  });
  $('#fGo').onclick = reload;
  $('#fQ').onkeydown = (e) => { if (e.key === 'Enter') reload(); };
  const form = (c = {}) => [
    { name: 'soCan', label: 'Số căn', required: true, value: c.soCan },
    { name: 'tang', label: 'Tầng (1–30)', type: 'number', min: 1, max: 30, required: true, value: c.tang },
    { name: 'dienTich', label: 'Diện tích (m²)', type: 'number', step: '0.01', min: 1, required: true, value: c.dienTich },
    { name: 'loaiCan', label: 'Loại căn', type: 'select', options: LOAI_CAN, required: true, value: c.loaiCan || 'CAN_HO' },
    { name: 'trangThai', label: 'Trạng thái', type: 'select', options: TT_CAN, required: true, value: c.trangThai || 'TRONG' },
    { name: 'ghiChu', label: 'Ghi chú', value: c.ghiChu },
  ];
  bind(view, {
    add: async () => {
      if (await formModal('Thêm căn hộ', form(), { onSubmit: (v) => api('/api/admin/apartments', { method: 'POST', body: v }) })) {
        invalidate('apartments'); toast('Đã thêm căn hộ'); reload();
      }
    },
    edit: async (id) => {
      const c = rows.find((r) => String(r.id) === id);
      if (await formModal('Sửa căn hộ ' + c.soCan, form(c), { onSubmit: (v) => api('/api/admin/apartments/' + id, { method: 'PUT', body: v }) })) {
        invalidate('apartments'); toast('Đã cập nhật'); reload();
      }
    },
    del: async (id) => {
      if (!(await confirmBox('Xóa căn hộ này?'))) return;
      await api('/api/admin/apartments/' + id, { method: 'DELETE' });
      invalidate('apartments'); toast('Đã xóa'); reload();
    },
    view: async (id) => {
      const d = await api('/api/admin/apartments/' + id);
      infoModal(`Căn hộ ${d.canHo.soCan}`, `
        <p>Tầng ${d.canHo.tang} · ${label(d.canHo.loaiCan)} · ${num(d.canHo.dienTich)} m² · ${badge(d.canHo.trangThai)}</p>
        <h4>Nhân khẩu đang cư trú</h4>
        ${table([
          { label: 'Họ tên', render: (r) => esc(r.hoTen) },
          { label: 'Quan hệ', render: (r) => label(r.quanHeChuHo) },
          { label: 'Cư trú', render: (r) => badge(r.loaiCuTru) },
          { label: 'Từ ngày', render: (r) => date(r.tuNgay) },
        ], d.thanhVien, 'Chưa có cư dân')}
        <h4>Phương tiện</h4>
        ${table([
          { label: 'Biển số', render: (r) => esc(r.bienSo) },
          { label: 'Loại', render: (r) => label(r.loaiXe) },
          { label: 'Chủ xe', render: (r) => esc(r.chuXe || '') },
        ], d.phuongTien, 'Không có phương tiện')}`);
    },
  });
}

// ======================= Cư dân & Cư trú / People =======================
async function people(view, tab = 'byfloor', params = {}) {
  const body = tabs(view, [['byfloor', 'Theo tầng & căn hộ'], ['residents', 'Cư dân'], ['residency', 'Cư trú / Tạm trú / Tạm vắng'], ['accounts', 'Tài khoản']], tab, (t) => people(view, t));
  if (tab === 'byfloor') return floorTab(body, params);
  if (tab === 'residents') return residentsTab(body, view);
  if (tab === 'residency') return residencyTab(body, view);
  return accountsTab(body, view);
}

// ---------- Bộ duyệt căn hộ (tầng → thẻ căn hộ → ngăn chi tiết) dùng cho Cư dân và Phương tiện ----------
async function loadExplorerData() {
  const [apts, residencies, vehiclesRows, accounts, moveOuts, requests] = await Promise.all([
    api('/api/admin/apartments'),
    api('/api/admin/residencies' + qs({ active: true })),
    api('/api/admin/vehicles' + qs({ active: true })),
    api('/api/admin/accounts'),
    api('/api/admin/move-outs'),
    api('/api/admin/vehicle-requests' + qs({ trangThai: 'CHO_DUYET' })),
  ]);
  cache.apartments = apts;
  return { apts, residencies, vehicles: vehiclesRows, accounts, moveOuts, requests };
}

const today = () => new Date().toISOString().slice(0, 10);

/** Cấp tài khoản cho căn hộ và hiển thị mật khẩu tạm đúng một lần */
async function grantAccount(canHoId) {
  const res = await api('/api/admin/accounts', { method: 'POST', body: { canHoId } });
  await credentialModal({ soCan: res.taiKhoan.soCan, hoTen: res.taiKhoan.chuHo, username: res.taiKhoan.tenDangNhap, password: res.matKhauTamThoi });
  toast('Đã cấp tài khoản cho căn ' + res.taiKhoan.soCan);
  return true;
}

const vnd = (v) => money(v);

/** Duyệt yêu cầu xe / approve a vehicle request */
async function approveRequest(r) {
  if (!(await confirmBox(`Duyệt yêu cầu ${label(r.loaiYeuCau).toLowerCase()} xe ${r.bienSo || ''} của căn ${r.soCan}? Sau khi duyệt, thay đổi có hiệu lực và được tính phí gửi xe.`))) return false;
  await api(`/api/admin/vehicle-requests/${r.id}/approve`, { method: 'POST' });
  invalidate('apartments');
  toast('Đã duyệt yêu cầu');
  return true;
}

/** Từ chối yêu cầu xe, bắt buộc có lý do / reject with a mandatory reason */
async function rejectRequest(r) {
  const ok = await formModal(`Từ chối yêu cầu — căn ${r.soCan}`, [
    { type: 'html', html: `<p><strong>${esc(label(r.loaiYeuCau))}</strong> · ${esc(r.bienSo || '—')} · gửi bởi ${esc(r.nguoiGui || '—')}</p>` },
    { name: 'lyDo', label: 'Lý do (cư dân sẽ thấy)', type: 'textarea', required: true, placeholder: 'VD: Biểu mẫu thiếu chữ ký / biển số không khớp giấy tờ' },
  ], { submitText: 'Từ chối', onSubmit: (v) => api(`/api/admin/vehicle-requests/${r.id}/reject`, { method: 'POST', body: { lyDo: v.lyDo } }) });
  if (ok) toast('Đã từ chối yêu cầu');
  return Boolean(ok);
}

/** Danh sách kiểm tra + biểu mẫu chuyển đi / move-out checklist + form */
async function moveOutFlow(p) {
  const chk = await api(`/api/admin/apartments/${p.canHoId}/move-out-check`);
  if (!chk.coTheChuyenDi) { toast(chk.lyDoKhongThe || 'Không có gì để kết thúc', 'bad'); return false; }
  const debt = chk.soHoaDonNo > 0;
  const li = (ok, html) => `<li class="${ok ? 'ok' : 'warn'}">${icon(ok ? 'check' : 'info', 15)}<span>${html}</span></li>`;
  const list = `<ul class="checklist">
    ${li(true, `Kết thúc cư trú của <strong>${chk.soCuTruDangO}</strong> người${chk.tenChuHo ? ` (chủ hộ ${esc(chk.tenChuHo)})` : ''}`)}
    ${li(true, `Hủy đăng ký <strong>${chk.soXeDangDangKy}</strong> phương tiện${chk.soYeuCauXeChoDuyet ? `, từ chối <strong>${chk.soYeuCauXeChoDuyet}</strong> yêu cầu xe đang chờ duyệt` : ''}`)}
    ${li(true, chk.coTaiKhoan ? `Xóa tài khoản đăng nhập <strong>${esc(chk.tenDangNhap)}</strong>` : 'Căn hộ chưa có tài khoản đăng nhập')}
    ${li(true, 'Giữ hóa đơn &amp; thanh toán theo căn hộ (kèm tên chủ hộ tại thời điểm chuyển đi); căn hộ về trạng thái “Trống”')}
    ${li(!debt, debt ? `Còn nợ <strong>${vnd(chk.noConLai)}</strong> (${chk.soHoaDonNo} hóa đơn) — thu đủ hoặc xác nhận bảo lưu bên dưới` : 'Không còn công nợ')}</ul>
    ${debt ? `<div class="table-wrap"><table class="mini"><thead><tr><th>Hóa đơn</th><th>Đợt</th><th class="num">Còn nợ</th></tr></thead><tbody>${chk.hoaDonNo.map((h) => `<tr><td><code>${esc(h.maHoaDon)}</code></td><td>${esc(h.dot)}</td><td class="num">${vnd(h.conLai)}</td></tr>`).join('')}</tbody></table></div>` : ''}`;
  const fields = [
    { type: 'html', html: list },
    { name: 'ngayChuyenDi', label: 'Ngày chuyển đi', type: 'date', required: true, value: today(), max: today() },
  ];
  if (debt) {
    fields.push(
      { name: 'baoLuuNo', label: 'Đã trao đổi với chủ hộ và xác nhận bảo lưu công nợ (hóa đơn vẫn truy thu theo căn hộ)', type: 'checkbox', full: true },
      { name: 'ghiChuNo', label: 'Ghi chú xác nhận (ai xác nhận, hình thức, hạn thanh toán)', type: 'textarea', hint: 'Tối thiểu 5 ký tự — lưu vào hồ sơ chuyển đi', full: true },
    );
  }
  const res = await formModal(`Chuyển đi — căn ${chk.soCan}`, fields, {
    wide: true,
    submitText: 'Xác nhận chuyển đi',
    onSubmit: (v) => {
      if (debt && !v.baoLuuNo) throw new Error('Căn còn nợ: hãy thu đủ rồi chuyển đi, hoặc tích xác nhận bảo lưu công nợ.');
      return api(`/api/admin/apartments/${p.canHoId}/move-out`, { method: 'POST', body: { ngayChuyenDi: v.ngayChuyenDi, baoLuuNo: Boolean(v.baoLuuNo), ghiChuNo: v.ghiChuNo } });
    },
  });
  if (res && res.id) { invalidate('apartments', 'residents'); toast(`Đã chuyển đi — căn ${chk.soCan} về trạng thái Trống`); return true; }
  return false;
}

/** Ẩn danh dữ liệu cá nhân sau chuyển đi / anonymise personal data after a move-out */
async function anonymiseFlow(p) {
  const o = p.row;
  const expired = o && o.daHetHanLuuTru;
  const res = await formModal(`Ẩn danh dữ liệu — căn ${p.apt.soCan}`, [
    { type: 'html', html: `<p>Xóa CCCD, số điện thoại, email, ngày sinh… và đổi họ tên các cư dân của hộ đã chuyển đi (${date(o.ngayChuyenDi)}) thành “Cư dân đã ẩn danh”. <strong>Không hoàn tác.</strong> Hóa đơn và thanh toán vẫn giữ để đối soát.</p>
      <p class="hint">Chứng từ kế toán lưu đến <strong>${date(o.hanLuuTru)}</strong>${expired ? ' (đã hết hạn)' : ''}. Trước thời điểm đó chỉ ẩn danh được khi có yêu cầu xóa dữ liệu của chủ thể (NĐ 13/2023, Điều 16).</p>` },
    { name: 'lyDo', label: 'Lý do', type: 'select', required: true, value: expired ? 'HET_THOI_HAN_LUU_TRU' : 'YEU_CAU_NGHI_DINH_13', options: ['HET_THOI_HAN_LUU_TRU', 'YEU_CAU_NGHI_DINH_13'], full: true },
    { name: 'ghiChu', label: 'Ghi chú (với yêu cầu NĐ 13: người yêu cầu, ngày nhận, hình thức)', type: 'textarea', full: true },
  ], { wide: true, submitText: 'Ẩn danh dữ liệu', onSubmit: (v) => api(`/api/admin/move-outs/${o.id}/anonymise`, { method: 'POST', body: { lyDo: v.lyDo, ghiChu: v.ghiChu } }) });
  if (res) { invalidate('residents'); toast('Đã ẩn danh dữ liệu cá nhân'); }
  return Boolean(res);
}

async function explorerAction(act, p) {
  const ownerOptions = (extra) => {
    const list = p.members.map((m) => [m.cuDanId, m.hoTen]);
    if (extra && extra.cuDanId && !list.some(([id]) => id === extra.cuDanId)) list.push([extra.cuDanId, extra.chuXe]);
    return list;
  };
  const vehicleForm = (x = {}) => [
    { name: 'bienSo', label: 'Biển số', required: true, value: x.bienSo, placeholder: 'VD: 29B1-123.45' },
    { name: 'loaiXe', label: 'Loại xe', type: 'select', options: ['XE_MAY', 'O_TO'], required: true, value: x.loaiXe || 'XE_MAY' },
    { name: 'cuDanId', label: 'Chủ xe (thành viên của căn)', type: 'select', options: ownerOptions(x), value: x.cuDanId, full: true },
    { name: 'hangXe', label: 'Hãng xe', value: x.hangXe },
    { name: 'mauXe', label: 'Màu', value: x.mauXe },
    { name: 'tuNgay', label: 'Từ ngày', type: 'date', value: x.tuNgay || today() },
  ];
  switch (act) {
    case 'grant':
      return grantAccount(p.canHoId);
    case 'moveOut':
      return moveOutFlow(p);
    case 'anonymise':
      return anonymiseFlow(p);
    case 'approveReq':
      return approveRequest(p.row);
    case 'rejectReq':
      return rejectRequest(p.row);
    case 'reqFile':
      await openFile(`/api/admin/vehicle-requests/${p.id}/file`);
      return false;
    case 'reset': {
      if (!(await confirmBox('Cấp lại mật khẩu tạm? Mật khẩu hiện tại sẽ không dùng được nữa và chủ hộ phải đổi mật khẩu khi đăng nhập.'))) return false;
      const res = await api(`/api/admin/accounts/${p.id}/reset-password`, { method: 'POST' });
      await credentialModal({ title: 'Đã cấp lại mật khẩu tạm', soCan: res.taiKhoan.soCan, hoTen: res.taiKhoan.chuHo, username: res.taiKhoan.tenDangNhap, password: res.matKhauTamThoi });
      return true;
    }
    case 'addMember': {
      const first = p.members.length === 0;
      const ok = await formModal(`Thêm cư trú — căn ${p.apt.soCan}`, [
        { name: 'cuDanId', label: 'Cư dân (đã có trong danh sách Cư dân)', type: 'select', options: await residentOptions(), required: true, full: true },
        { name: 'quanHeChuHo', label: 'Quan hệ với chủ hộ', type: 'select', options: QUAN_HE, required: true, value: first ? 'CHU_HO' : 'KHAC' },
        { name: 'loaiCuTru', label: 'Loại cư trú', type: 'select', options: LOAI_CU_TRU, required: true, value: 'THUONG_TRU' },
        { name: 'tuNgay', label: 'Từ ngày', type: 'date', required: true, value: today() },
        { name: 'denNgay', label: 'Đến ngày (tạm trú/tạm vắng)', type: 'date' },
        { name: 'ghiChu', label: 'Ghi chú', full: true },
      ], { submitText: 'Thêm', onSubmit: (v) => api('/api/admin/residencies', { method: 'POST', body: { ...v, canHoId: p.canHoId, laChuHo: v.quanHeChuHo === 'CHU_HO' } }) });
      if (ok) toast('Đã đăng ký cư trú');
      return Boolean(ok);
    }
    case 'endMember': {
      const ok = await formModal('Kết thúc cư trú (chuyển đi)', [
        { name: 'denNgay', label: 'Ngày kết thúc', type: 'date', required: true, value: today() },
      ], { onSubmit: (v) => api(`/api/admin/residencies/${p.id}/end`, { method: 'POST', body: v }) });
      if (ok) toast('Đã kết thúc cư trú');
      return Boolean(ok);
    }
    case 'addVehicle': {
      const ok = await formModal(`Đăng ký xe — căn ${p.apt.soCan}`, vehicleForm(), { submitText: 'Đăng ký', onSubmit: (v) => api('/api/admin/vehicles', { method: 'POST', body: { ...v, canHoId: p.canHoId } }) });
      if (ok) toast('Đã đăng ký xe');
      return Boolean(ok);
    }
    case 'editVehicle': {
      const ok = await formModal(`Sửa đăng ký xe — căn ${p.apt.soCan}`, vehicleForm(p.row), { onSubmit: (v) => api('/api/admin/vehicles/' + p.id, { method: 'PUT', body: { ...v, canHoId: p.canHoId } }) });
      if (ok) toast('Đã cập nhật');
      return Boolean(ok);
    }
    case 'endVehicle': {
      if (!(await confirmBox('Hủy đăng ký xe này (giữ lịch sử)?'))) return false;
      await api(`/api/admin/vehicles/${p.id}/end`, { method: 'POST', body: {} });
      toast('Đã hủy đăng ký xe');
      return true;
    }
    default:
      return false;
  }
}

async function floorTab(body, params = {}) {
  body.innerHTML = '<div id="exRoot"></div>';
  await mountExplorer($('#exRoot', body), { mode: 'people', params, loadData: loadExplorerData, onAction: explorerAction });
}

async function residentsTab(body, view, q = '') {
  const rows = await api('/api/admin/residents' + qs({ q }));
  body.innerHTML = `<div class="toolbar"><input id="rq" placeholder="Tìm theo tên, CCCD, SĐT…" value="${esc(q)}">
      <button class="btn ghost" id="rGo">Tìm</button><span class="spacer"></span>
      <button class="btn primary" data-act="add">+ Thêm cư dân</button></div>
    ${table([
      { label: 'Họ tên', render: (r) => `<strong>${esc(r.hoTen)}</strong>` },
      { label: 'Ngày sinh', render: (r) => date(r.ngaySinh) },
      { label: 'Giới tính', render: (r) => label(r.gioiTinh) },
      { label: 'CCCD', render: (r) => esc(r.cccd || '') },
      { label: 'SĐT', render: (r) => esc(r.soDienThoai || '') },
      { label: 'Nghề nghiệp', render: (r) => esc(r.ngheNghiep || '') },
      { label: '', render: (r) => actions(btn('edit', r.id, 'Sửa'), btn('del', r.id, 'Xóa', 'danger')) },
    ], rows)}`;
  const reload = () => residentsTab(body, view, $('#rq').value.trim());
  $('#rGo').onclick = reload;
  $('#rq').onkeydown = (e) => { if (e.key === 'Enter') reload(); };
  const form = (r = {}) => [
    { name: 'hoTen', label: 'Họ tên', required: true, value: r.hoTen, full: true },
    { name: 'ngaySinh', label: 'Ngày sinh', type: 'date', value: r.ngaySinh },
    { name: 'gioiTinh', label: 'Giới tính', type: 'select', options: ['NAM', 'NU', 'KHAC'], value: r.gioiTinh },
    { name: 'cccd', label: 'CCCD', value: r.cccd },
    { name: 'soDienThoai', label: 'Số điện thoại', value: r.soDienThoai },
    { name: 'email', label: 'Email', type: 'email', value: r.email },
    { name: 'ngheNghiep', label: 'Nghề nghiệp', value: r.ngheNghiep },
    { name: 'queQuan', label: 'Quê quán', value: r.queQuan, full: true },
  ];
  bind(view, {
    add: async () => {
      if (await formModal('Thêm cư dân', form(), { onSubmit: (v) => api('/api/admin/residents', { method: 'POST', body: v }) })) {
        invalidate('residents'); toast('Đã thêm cư dân'); reload();
      }
    },
    edit: async (id) => {
      const r = rows.find((x) => String(x.id) === id);
      if (await formModal('Sửa cư dân', form(r), { onSubmit: (v) => api('/api/admin/residents/' + id, { method: 'PUT', body: v }) })) {
        invalidate('residents'); toast('Đã cập nhật'); reload();
      }
    },
    del: async (id) => {
      if (!(await confirmBox('Xóa cư dân này?'))) return;
      await api('/api/admin/residents/' + id, { method: 'DELETE' });
      invalidate('residents'); toast('Đã xóa'); reload();
    },
  });
}

const QUAN_HE = ['CHU_HO', 'VO_CHONG', 'CON', 'BO_ME', 'ANH_CHI_EM', 'NGUOI_THUE', 'KHAC'];
const LOAI_CU_TRU = ['THUONG_TRU', 'TAM_TRU', 'TAM_VANG'];

async function residencyTab(body, view, f = { active: true }) {
  const rows = await api('/api/admin/residencies' + qs(f));
  const apts = await apartmentOptions();
  body.innerHTML = `<div class="toolbar">
      <select id="cCan">${options(apts, f.canHoId, 'Tất cả căn hộ')}</select>
      <select id="cLoai">${options(LOAI_CU_TRU, f.loai, 'Mọi loại cư trú')}</select>
      <label class="check"><input type="checkbox" id="cActive" ${f.active ? 'checked' : ''}> Chỉ đang hiệu lực</label>
      <button class="btn ghost" id="cGo">Lọc</button><span class="spacer"></span>
      <button class="btn primary" data-act="add">+ Đăng ký cư trú</button></div>
    ${table([
      { label: 'Căn hộ', render: (r) => `<strong>${esc(r.soCan)}</strong>` },
      { label: 'Họ tên', render: (r) => esc(r.hoTen) },
      { label: 'Quan hệ chủ hộ', render: (r) => label(r.quanHeChuHo) },
      { label: 'Loại', render: (r) => badge(r.loaiCuTru) },
      { label: 'Từ ngày', render: (r) => date(r.tuNgay) },
      { label: 'Đến ngày', render: (r) => date(r.denNgay) },
      { label: 'Ghi chú', render: (r) => esc(r.ghiChu || '') },
      { label: '', render: (r) => r.denNgay ? '' : actions(btn('edit', r.id, 'Sửa'), btn('end', r.id, 'Kết thúc', 'danger')) },
    ], rows)}`;
  const reload = () => residencyTab(body, view, { canHoId: $('#cCan').value, loai: $('#cLoai').value, active: $('#cActive').checked });
  $('#cGo').onclick = reload;
  const form = async (r = {}) => [
    { name: 'cuDanId', label: 'Cư dân', type: 'select', options: await residentOptions(), required: true, value: r.cuDanId, full: true },
    { name: 'canHoId', label: 'Căn hộ', type: 'select', options: apts, required: true, value: r.canHoId },
    { name: 'quanHeChuHo', label: 'Quan hệ với chủ hộ', type: 'select', options: QUAN_HE, required: true, value: r.quanHeChuHo || 'KHAC' },
    { name: 'loaiCuTru', label: 'Loại cư trú', type: 'select', options: LOAI_CU_TRU, required: true, value: r.loaiCuTru || 'THUONG_TRU' },
    { name: 'tuNgay', label: 'Từ ngày', type: 'date', required: true, value: r.tuNgay || new Date().toISOString().slice(0, 10) },
    { name: 'denNgay', label: 'Đến ngày (tạm trú/tạm vắng)', type: 'date', value: r.denNgay },
    { name: 'ghiChu', label: 'Ghi chú', value: r.ghiChu },
  ];
  const submit = (url, method) => (v) => api(url, { method, body: { ...v, laChuHo: v.quanHeChuHo === 'CHU_HO' } });
  bind(view, {
    add: async () => {
      if (await formModal('Đăng ký cư trú', await form(), { onSubmit: submit('/api/admin/residencies', 'POST') })) { toast('Đã đăng ký'); reload(); }
    },
    edit: async (id) => {
      const r = rows.find((x) => String(x.id) === id);
      if (await formModal('Sửa cư trú', await form(r), { onSubmit: submit('/api/admin/residencies/' + id, 'PUT') })) { toast('Đã cập nhật'); reload(); }
    },
    end: async (id) => {
      const v = await formModal('Kết thúc cư trú (chuyển đi)', [
        { name: 'denNgay', label: 'Ngày kết thúc', type: 'date', required: true, value: new Date().toISOString().slice(0, 10) },
      ], { onSubmit: (v) => api(`/api/admin/residencies/${id}/end`, { method: 'POST', body: v }) });
      if (v) { toast('Đã kết thúc cư trú'); reload(); }
    },
  });
}

async function accountsTab(body, view) {
  const [rows, residencies] = await Promise.all([api('/api/admin/accounts'), api('/api/admin/residencies' + qs({ active: true }))]);
  const hasAccount = new Set(rows.filter((r) => r.canHoId).map((r) => r.canHoId));
  const eligible = residencies.filter((r) => r.laChuHo && !hasAccount.has(r.canHoId))
    .sort((a, b) => a.soCan.localeCompare(b.soCan, 'vi', { numeric: true })).map((r) => [r.canHoId, `Căn ${r.soCan} — chủ hộ ${r.hoTen}`]);
  body.innerHTML = `<div class="toolbar"><span class="hint">Mỗi căn hộ một tài khoản: <strong>tên đăng nhập = số căn hộ</strong>, mật khẩu tạm do hệ thống sinh (hiển thị một lần), chủ hộ phải đổi mật khẩu ở lần đăng nhập đầu.</span><span class="spacer"></span>
      <button class="btn primary" data-act="add">${icon('plus', 16)} Cấp tài khoản theo căn hộ</button></div>
    ${table([
      { label: 'Tên đăng nhập', render: (r) => `<strong>${esc(r.tenDangNhap)}</strong>` },
      { label: 'Căn hộ', render: (r) => (r.soCan ? esc(r.soCan) : '—') },
      { label: 'Chủ hộ', render: (r) => (r.chuHo ? esc(r.chuHo) : '—') },
      { label: 'CCCD chủ hộ', render: (r) => (r.cccdChuHo ? `<code>${esc(r.cccdChuHo)}</code>` : '—') },
      { label: 'Vai trò', render: (r) => label(r.vaiTro) },
      { label: 'Kích hoạt', render: (r) => (r.kichHoat ? '<span class="badge ok">Hoạt động</span>' : '<span class="badge bad">Khóa</span>') + (r.mustChangePassword ? ' <span class="badge warn">Chờ đổi mật khẩu</span>' : '') },
      { label: 'Đăng nhập gần nhất', render: (r) => dateTime(r.lanDangNhapCuoi) },
      { label: '', render: (r) => (r.vaiTro === 'RESIDENT' ? actions(btn('reset', r.id, 'Cấp lại mật khẩu')) : '') },
    ], rows)}`;
  bind(view, {
    add: async () => {
      if (!eligible.length) { toast('Mọi căn hộ có chủ hộ đều đã có tài khoản', 'bad'); return; }
      const res = await formModal('Cấp tài khoản theo căn hộ', [
        { type: 'html', html: '<p class="hint">Chỉ liệt kê căn hộ đã có chủ hộ đang cư trú và chưa có tài khoản. Căn hộ sẽ chuyển sang trạng thái “Đang ở”.</p>' },
        { name: 'canHoId', label: 'Căn hộ', type: 'select', options: eligible, required: true, full: true },
      ], { submitText: 'Cấp tài khoản', onSubmit: (v) => api('/api/admin/accounts', { method: 'POST', body: { canHoId: Number(v.canHoId) } }) });
      if (res && res.matKhauTamThoi) {
        await credentialModal({ soCan: res.taiKhoan.soCan, hoTen: res.taiKhoan.chuHo, username: res.taiKhoan.tenDangNhap, password: res.matKhauTamThoi });
        invalidate('apartments');
        accountsTab(body, view);
      }
    },
    reset: async (id) => {
      if (!(await confirmBox('Cấp lại mật khẩu tạm? Mật khẩu hiện tại sẽ không dùng được nữa.'))) return;
      const res = await api(`/api/admin/accounts/${id}/reset-password`, { method: 'POST' });
      await credentialModal({ title: 'Đã cấp lại mật khẩu tạm', soCan: res.taiKhoan.soCan, hoTen: res.taiKhoan.chuHo, username: res.taiKhoan.tenDangNhap, password: res.matKhauTamThoi });
      accountsTab(body, view);
    },
  });
}

// ======================= Khoản thu & Đợt thu / Fees & periods =======================
const LOAI_KHOAN = ['DICH_VU', 'QUAN_LY', 'GUI_XE', 'DIEN', 'NUOC', 'INTERNET', 'DONG_GOP'];
const CACH_TINH = ['THEO_M2', 'THEO_XE', 'THEO_CHI_SO', 'CO_DINH', 'TU_NGUYEN'];

async function fees(view) {
  const [list, periods] = await Promise.all([api('/api/admin/fees'), api('/api/admin/periods')]);
  view.innerHTML = `
    <div class="card"><div class="card-head"><h3>Danh mục khoản thu</h3><button class="btn primary" data-act="addFee">+ Thêm khoản thu</button></div>
    ${table([
      { label: 'Mã', render: (r) => `<code>${esc(r.ma)}</code>` },
      { label: 'Tên khoản thu', render: (r) => `<strong>${esc(r.ten)}</strong><br><small>${esc(r.moTa || '')}</small>` },
      { label: 'Loại', render: (r) => label(r.loai) },
      { label: 'Cách tính', render: (r) => label(r.cachTinh) },
      { label: 'Đơn giá', cls: 'num', render: (r) => `${money(r.donGia)} <small>${esc(r.donVi)}</small>` },
      { label: 'Bắt buộc', render: (r) => (r.batBuoc ? 'Bắt buộc' : 'Tự nguyện') },
      { label: 'Kích hoạt', render: (r) => (r.kichHoat ? '<span class="badge ok">Áp dụng</span>' : '<span class="badge muted">Tắt</span>') },
      { label: '', render: (r) => actions(btn('editFee', r.id, 'Sửa'), btn('delFee', r.id, 'Xóa', 'danger')) },
    ], list)}</div>
    <div class="card"><div class="card-head"><h3>Đợt thu</h3><button class="btn primary" data-act="addPeriod">+ Tạo đợt thu</button></div>
    <p class="hint">Đợt <strong>Đóng góp</strong> là quỹ tự nguyện: chỉ Ban quản trị tạo/đóng quỹ; cư dân tự chọn quỹ đang mở và đóng góp (nhiều lần, tối thiểu 10.000 đ) trên cổng cư dân — không lập hóa đơn hàng loạt.</p>
    ${table([
      { label: 'Mã đợt', render: (r) => `<code>${esc(r.maDot)}</code>` },
      { label: 'Tên đợt', render: (r) => `<strong>${esc(r.ten)}</strong>` },
      { label: 'Loại', render: (r) => label(r.loai) },
      { label: 'Thời gian', render: (r) => `${date(r.tuNgay)} – ${date(r.denNgay)}` },
      { label: 'Hạn nộp', render: (r) => date(r.hanNop) },
      { label: 'Trạng thái', render: (r) => badge(r.trangThai) },
      { label: '', render: (r) => actions(btn('editPeriod', r.id, 'Sửa'), btn('delPeriod', r.id, 'Xóa', 'danger')) },
    ], periods)}</div>`;
  const feeForm = (k = {}) => [
    { name: 'ma', label: 'Mã', required: true, value: k.ma },
    { name: 'ten', label: 'Tên khoản thu', required: true, value: k.ten },
    { name: 'loai', label: 'Loại', type: 'select', options: LOAI_KHOAN, required: true, value: k.loai || 'DICH_VU' },
    { name: 'cachTinh', label: 'Cách tính', type: 'select', options: CACH_TINH, required: true, value: k.cachTinh || 'THEO_M2' },
    { name: 'donGia', label: 'Đơn giá (đ)', type: 'number', min: 0, step: '1', required: true, value: k.donGia },
    { name: 'donVi', label: 'Đơn vị', required: true, value: k.donVi || 'đ/tháng' },
    { name: 'batBuoc', label: 'Bắt buộc', type: 'checkbox', value: k.batBuoc ?? true },
    { name: 'kichHoat', label: 'Đang áp dụng', type: 'checkbox', value: k.kichHoat ?? true },
    { name: 'moTa', label: 'Mô tả', type: 'textarea', value: k.moTa },
  ];
  const periodForm = (d = {}) => [
    { name: 'maDot', label: 'Mã đợt', required: true, value: d.maDot, placeholder: 'VD: T12-2026' },
    { name: 'ten', label: 'Tên đợt', required: true, value: d.ten },
    { name: 'loai', label: 'Loại', type: 'select', options: ['HANG_THANG', 'DONG_GOP'], required: true, value: d.loai || 'HANG_THANG' },
    { name: 'trangThai', label: 'Trạng thái', type: 'select', options: ['MO', 'DONG'], required: true, value: d.trangThai || 'MO' },
    { name: 'tuNgay', label: 'Từ ngày', type: 'date', required: true, value: d.tuNgay },
    { name: 'denNgay', label: 'Đến ngày', type: 'date', required: true, value: d.denNgay },
    { name: 'hanNop', label: 'Hạn nộp', type: 'date', required: true, value: d.hanNop },
  ];
  const reload = () => fees(view);
  bind(view, {
    addFee: async () => { if (await formModal('Thêm khoản thu', feeForm(), { onSubmit: (v) => api('/api/admin/fees', { method: 'POST', body: v }) })) { toast('Đã thêm'); reload(); } },
    editFee: async (id) => {
      const k = list.find((x) => String(x.id) === id);
      if (await formModal('Sửa khoản thu', feeForm(k), { onSubmit: (v) => api('/api/admin/fees/' + id, { method: 'PUT', body: v }) })) { toast('Đã cập nhật'); reload(); }
    },
    delFee: async (id) => { if (await confirmBox('Xóa khoản thu này?')) { await api('/api/admin/fees/' + id, { method: 'DELETE' }); toast('Đã xóa'); reload(); } },
    addPeriod: async () => {
      if (await formModal('Tạo đợt thu', periodForm(), { onSubmit: (v) => api('/api/admin/periods', { method: 'POST', body: v }) })) { invalidate('periods'); toast('Đã tạo đợt thu'); reload(); }
    },
    editPeriod: async (id) => {
      const d = periods.find((x) => String(x.id) === id);
      if (await formModal('Sửa đợt thu', periodForm(d), { onSubmit: (v) => api('/api/admin/periods/' + id, { method: 'PUT', body: v }) })) { invalidate('periods'); toast('Đã cập nhật'); reload(); }
    },
    delPeriod: async (id) => { if (await confirmBox('Xóa đợt thu này?')) { await api('/api/admin/periods/' + id, { method: 'DELETE' }); invalidate('periods'); toast('Đã xóa'); reload(); } },
  });
}

// ======================= Hóa đơn & Thanh toán / Invoices & payments =======================
async function invoices(view, tab = 'invoices', f = {}) {
  const body = tabs(view, [['invoices', 'Hóa đơn'], ['payments', 'Lịch sử thanh toán']], tab, (t) => invoices(view, t));
  const periods = await periodOptions();
  if (tab === 'payments') {
    const rows = await api('/api/admin/payments');
    body.innerHTML = `<div class="toolbar"><span class="hint">${rows.length} giao dịch</span><span class="spacer"></span>
      <button class="btn ghost" data-act="xlsxPay">⬇ Xuất Excel thanh toán</button></div>
      ${table([
        { label: 'Thời điểm', render: (r) => dateTime(r.thoiDiem) },
        { label: 'Hóa đơn', render: (r) => `<code>${esc(r.maHoaDon)}</code>` },
        { label: 'Căn', render: (r) => esc(r.soCan) },
        { label: 'Đợt', render: (r) => esc(r.dotThu) },
        { label: 'Số tiền', cls: 'num', render: (r) => money(r.soTien) },
        { label: 'Phương thức', render: (r) => label(r.phuongThuc) },
        { label: 'Mã GD', render: (r) => esc(r.maGiaoDich || '') },
        { label: 'Người ghi nhận', render: (r) => esc(r.nguoiGhiNhan || '') },
      ], rows)}`;
    bind(view, { xlsxPay: () => download('/api/admin/export/payments', 'thanh-toan.xlsx') });
    return;
  }
  const apiF = { ...f };
  if (f.trangThai === 'CON_NO') delete apiF.trangThai;
  let rows = await api('/api/admin/invoices' + qs(apiF));
  if (f.trangThai === 'CON_NO') rows = rows.filter((r) => r.trangThai !== 'DA_NOP');
  const total = rows.reduce((s, r) => s + Number(r.tongTien), 0);
  const paid = rows.reduce((s, r) => s + Number(r.daThanhToan), 0);
  body.innerHTML = `<div class="toolbar">
      <select id="iDot">${options(periods, f.dotThuId, 'Tất cả đợt thu')}</select>
      <select id="iTT">${options([['CON_NO', 'Còn nợ (chưa nộp + nộp một phần)'], 'CHUA_NOP', 'NOP_MOT_PHAN', 'DA_NOP'], f.trangThai, 'Mọi trạng thái')}</select>
      <button class="btn ghost" id="iGo">Lọc</button><span class="spacer"></span>
      <button class="btn ghost" data-act="xlsx">⬇ Xuất Excel hóa đơn</button>
      <button class="btn primary" data-act="generate">⚡ Lập hóa đơn hàng loạt</button></div>
    <p class="hint">${rows.length} hóa đơn · Phải thu <b>${money(total)}</b> · Đã thu <b>${money(paid)}</b> · Còn nợ <b>${money(total - paid)}</b></p>
    ${table([
      { label: 'Mã hóa đơn', render: (r) => `<code>${esc(r.maHoaDon)}</code>` },
      { label: 'Căn', render: (r) => `<strong>${esc(r.soCan)}</strong>` },
      { label: 'Đợt thu', render: (r) => esc(r.dotThu) },
      { label: 'Tổng tiền', cls: 'num', render: (r) => money(r.tongTien) },
      { label: 'Đã thu', cls: 'num', render: (r) => money(r.daThanhToan) },
      { label: 'Còn nợ', cls: 'num', render: (r) => money(r.conNo) },
      { label: 'Trạng thái', render: (r) => badge(r.trangThai) },
      { label: 'Hạn nộp', render: (r) => date(r.hanNop) },
      { label: '', render: (r) => actions(btn('detail', r.id, 'Chi tiết'), r.trangThai !== 'DA_NOP' ? btn('pay', r.id, 'Thu tiền', 'primary') : '') },
    ], rows)}`;
  const reload = () => invoices(view, 'invoices', { dotThuId: $('#iDot').value, trangThai: $('#iTT').value });
  $('#iGo').onclick = reload;
  bind(view, {
    xlsx: () => download('/api/admin/export/invoices' + qs({ dotThuId: $('#iDot').value }), 'hoa-don.xlsx'),
    generate: async () => {
      const open = (await lookup('periods', '/api/admin/periods', true)).filter((d) => d.trangThai === 'MO' && d.loai === 'HANG_THANG').map((d) => [d.id, d.ten]);
      const r = await formModal('Lập hóa đơn hàng loạt', [
        { type: 'html', html: '<p class="hint">Hệ thống lập hóa đơn cho mọi căn đang sử dụng (không phải "Trống"): phí dịch vụ & quản lý theo m², phí gửi xe theo số xe đăng ký, điện/nước/internet theo chỉ số tiện ích của đợt. Căn đã có hóa đơn sẽ được bỏ qua.</p>' },
        { name: 'dotThuId', label: 'Đợt thu hàng tháng (đang mở)', type: 'select', options: open, required: true, full: true },
      ], { submitText: 'Lập hóa đơn', onSubmit: (v) => api('/api/admin/invoices/generate', { method: 'POST', body: { dotThuId: Number(v.dotThuId) } }) });
      if (r) { toast(`Đã lập ${r.soHoaDonTao} hóa đơn, bỏ qua ${r.soBoQua}. Tổng ${money(r.tongTien)}`); reload(); }
    },
    detail: async (id) => {
      const h = await api('/api/admin/invoices/' + id);
      const pays = await api('/api/admin/payments' + qs({ hoaDonId: id }));
      infoModal('Hóa đơn ' + h.maHoaDon, invoiceDetailHtml(h, pays));
    },
    pay: async (id) => {
      const h = rows.find((x) => String(x.id) === id);
      const r = await formModal(`Thu tiền — ${h.maHoaDon}`, [
        { type: 'html', html: `<p>Căn <b>${esc(h.soCan)}</b> · Tổng ${money(h.tongTien)} · Đã thu ${money(h.daThanhToan)} · <b>Còn nợ ${money(h.conNo)}</b></p>` },
        { name: 'soTien', label: 'Số tiền thu (đ)', type: 'number', min: 1, step: '1', required: true, value: Number(h.conNo) },
        { name: 'phuongThuc', label: 'Phương thức', type: 'select', options: ['TIEN_MAT', 'CHUYEN_KHOAN', 'QR'], required: true, value: 'TIEN_MAT' },
        { name: 'nguoiNop', label: 'Người nộp' },
        { name: 'maGiaoDich', label: 'Mã giao dịch (nếu chuyển khoản)' },
        { name: 'ghiChu', label: 'Ghi chú', full: true },
      ], { submitText: 'Ghi nhận thanh toán', onSubmit: (v) => api('/api/admin/payments', { method: 'POST', body: { ...v, hoaDonId: Number(id) } }) });
      if (r) { toast(`Đã ghi nhận ${money(r.soTien)} — hóa đơn: ${label(r.trangThaiHoaDon)}`); reload(); }
    },
  });
}

function invoiceDetailHtml(h, pays = []) {
  return `<p>Căn <b>${esc(h.soCan)}</b> · ${esc(h.dotThu)} · Hạn nộp ${date(h.hanNop)} · ${badge(h.trangThai)}</p>
    ${groupedLines(h.chiTiet || [])}
    <div class="totals"><span>Tổng: <b>${money(h.tongTien)}</b></span><span>Đã thu: <b>${money(h.daThanhToan)}</b></span><span>Còn nợ: <b>${money(h.conNo)}</b></span></div>
    <h4>Thanh toán</h4>
    ${table([
      { label: 'Thời điểm', render: (r) => dateTime(r.thoiDiem) },
      { label: 'Số tiền', cls: 'num', render: (r) => money(r.soTien) },
      { label: 'Phương thức', render: (r) => label(r.phuongThuc) },
      { label: 'Mã GD', render: (r) => esc(r.maGiaoDich || '') },
    ], pays, 'Chưa có thanh toán')}`;
}

// ======================= Phương tiện & Tiện ích / Vehicles & utilities =======================
async function vehicles(view, tab = 'vehicles', f = {}) {
  const pendingCount = (await api('/api/admin/vehicle-requests' + qs({ trangThai: 'CHO_DUYET' }))).length;
  const body = tabs(view, [['vehicles', 'Phương tiện (gửi xe)'], ['requests', `Yêu cầu xe${pendingCount ? ` <span class="count warn">${pendingCount}</span>` : ''}`], ['readings', 'Chỉ số điện / nước / internet']], tab, (t) => vehicles(view, t));
  if (tab === 'requests') {
    body.innerHTML = `<p class="hint">Cư dân gửi yêu cầu đăng ký mới / gia hạn (kèm biểu mẫu) / hủy xe. Chỉ khi được duyệt thì xe mới có hiệu lực và tính phí; BQL vẫn có thể thêm hoặc hủy xe trực tiếp ở tab “Phương tiện”.</p><div id="rqRoot"></div>`;
    const apts = new Map((await lookup('apartments', '/api/admin/apartments', true)).map((c) => [c.id, c.tang]));
    await mountRequestQueue($('#rqRoot', body), {
      load: () => api('/api/admin/vehicle-requests'),
      floorOf: (id) => apts.get(id),
      act: async (a, r) => {
        try {
          if (a === 'approve') return await approveRequest(r);
          if (a === 'reject') return await rejectRequest(r);
          if (a === 'file') await openFile(`/api/admin/vehicle-requests/${r.id}/file`);
        } catch (err) { toast(err.message, 'bad'); }
        return false;
      },
    });
    return;
  }
  if (tab === 'vehicles') {
    body.innerHTML = `<p class="hint">Phí gửi xe: xe máy 70.000 đ/tháng · ô tô 1.200.000 đ/tháng. Chọn tầng → bấm căn hộ để xem, thêm, sửa hoặc hủy đăng ký xe${pendingCount ? `; có <strong>${pendingCount}</strong> yêu cầu đang chờ duyệt (huy hiệu đồng hồ trên thẻ căn)` : ''}.</p><div id="exRoot"></div>`;
    await mountExplorer($('#exRoot', body), { mode: 'vehicles', params: { canHoId: f.canHoId }, loadData: loadExplorerData, onAction: explorerAction });
    return;
  }
  const apts = await apartmentOptions();
  const periods = await periodOptions();
  const dotThuId = f.dotThuId ?? (periods[0] ? periods.find((p) => p[1].includes('tháng'))?.[0] ?? periods[0][0] : '');
  const rows = await api('/api/admin/utility-readings' + qs({ dotThuId, canHoId: f.canHoId }));
  body.innerHTML = `<div class="toolbar"><select id="uDot">${options(periods, dotThuId, 'Tất cả đợt')}</select>
      <select id="uCan">${options(apts, f.canHoId, 'Tất cả căn hộ')}</select>
      <button class="btn ghost" id="uGo">Lọc</button><span class="spacer"></span>
      <button class="btn primary" data-act="add">+ Nhập chỉ số</button></div>
    <p class="hint">Chỉ số là căn cứ đối soát với hóa đơn nhà cung cấp (thu hộ V2). Bỏ trống "Số tiền" để tự tính = tiêu thụ × đơn giá.</p>
    ${table([
      { label: 'Căn', render: (r) => `<strong>${esc(r.soCan)}</strong>` },
      { label: 'Đợt', render: (r) => esc(r.dotThu) },
      { label: 'Loại', render: (r) => label(r.loai) },
      { label: 'Chỉ số cũ → mới', cls: 'num', render: (r) => (r.loai === 'INTERNET' ? '—' : `${num(r.chiSoCu)} → ${num(r.chiSoMoi)}`) },
      { label: 'Tiêu thụ', cls: 'num', render: (r) => (r.loai === 'INTERNET' ? '—' : num(r.tieuThu)) },
      { label: 'Số tiền', cls: 'num', render: (r) => money(r.soTien) },
      { label: 'Mã HĐ NCC', render: (r) => esc(r.maHoaDonNcc || '') },
      { label: '', render: (r) => actions(btn('del', r.id, 'Xóa', 'danger')) },
    ], rows)}`;
  const reload = () => vehicles(view, 'readings', { dotThuId: $('#uDot').value, canHoId: $('#uCan').value });
  $('#uGo').onclick = reload;
  bind(view, {
    add: async () => {
      const ok = await formModal('Nhập chỉ số tiện ích', [
        { name: 'canHoId', label: 'Căn hộ', type: 'select', options: apts, required: true },
        { name: 'dotThuId', label: 'Đợt thu', type: 'select', options: periods, required: true, value: $('#uDot').value },
        { name: 'loai', label: 'Loại', type: 'select', options: ['DIEN', 'NUOC', 'INTERNET'], required: true },
        { name: 'maHoaDonNcc', label: 'Mã hóa đơn nhà cung cấp' },
        { name: 'chiSoCu', label: 'Chỉ số cũ', type: 'number', min: 0, step: '0.01' },
        { name: 'chiSoMoi', label: 'Chỉ số mới', type: 'number', min: 0, step: '0.01' },
        { name: 'soTien', label: 'Số tiền (để trống để tự tính)', type: 'number', min: 0, step: '1' },
        { name: 'ghiChu', label: 'Ghi chú' },
      ], { onSubmit: (v) => api('/api/admin/utility-readings', { method: 'POST', body: v }) });
      if (ok) { toast('Đã lưu chỉ số'); reload(); }
    },
    del: async (id) => { if (await confirmBox('Xóa chỉ số này?')) { await api('/api/admin/utility-readings/' + id, { method: 'DELETE' }); toast('Đã xóa'); reload(); } },
  });
}

// ======================= Thông báo / Notifications =======================
async function notifications(view) {
  const rows = await api('/api/admin/notifications');
  view.innerHTML = `<div class="toolbar"><small class="hint">${rows.length} thông báo · bấm vào tiêu đề để xem nội dung đầy đủ</small><span class="spacer"></span><button class="btn primary" data-act="add">+ Gửi thông báo</button></div>
    <div class="list">${rows.map((t) => `<details class="note acc-note"><summary>${badge(t.loai)}<strong>${esc(t.tieuDe)}</strong>
      <span class="spacer"></span><small>${t.soCan ? 'Căn ' + esc(t.soCan) : 'Toàn chung cư'} · ${dateTime(t.createdAt)}</small></summary>
      <p>${esc(t.noiDung)}</p><div class="row-actions">${btn('del', t.id, 'Xóa thông báo', 'danger')}</div></details>`).join('') || '<div class="empty">Chưa có thông báo</div>'}</div>`;
  bind(view, {
    add: async () => {
      const ok = await formModal('Gửi thông báo', [
        { name: 'tieuDe', label: 'Tiêu đề', required: true, full: true },
        { name: 'loai', label: 'Loại', type: 'select', options: ['CHUNG', 'THU_PHI', 'KHAN_CAP', 'SU_KIEN'], required: true },
        { name: 'canHoId', label: 'Gửi tới', type: 'select', options: await apartmentOptions(), placeholder: 'Toàn chung cư' },
        { name: 'noiDung', label: 'Nội dung', type: 'textarea', required: true },
      ], { submitText: 'Gửi', onSubmit: (v) => api('/api/admin/notifications', { method: 'POST', body: v }) });
      if (ok) { toast('Đã gửi thông báo'); notifications(view); }
    },
    del: async (id) => { if (await confirmBox('Xóa thông báo?')) { await api('/api/admin/notifications/' + id, { method: 'DELETE' }); toast('Đã xóa'); notifications(view); } },
  });
}

// ======================= Phản ánh / Feedback =======================
async function feedback(view, f = {}) {
  const apiF = { ...f };
  if (f.trangThai === 'CAN_XU_LY') delete apiF.trangThai;
  let rows = await api('/api/admin/feedback' + qs(apiF));
  if (f.trangThai === 'CAN_XU_LY') rows = rows.filter((r) => r.trangThai === 'MOI' || r.trangThai === 'DANG_XU_LY');
  view.innerHTML = `<div class="toolbar"><select id="pTT">${options([['CAN_XU_LY', 'Cần xử lý (mới + đang xử lý)'], 'MOI', 'DANG_XU_LY', 'DA_XU_LY', 'TU_CHOI'], f.trangThai, 'Mọi trạng thái')}</select>
      <button class="btn ghost" id="pGo">Lọc</button><small class="hint">${rows.length} phản ánh</small></div>
    ${table([
      { label: 'Thời gian', render: (r) => dateTime(r.createdAt) },
      { label: 'Nội dung', render: (r) => `<strong>${esc(r.tieuDe)}</strong><br><small>${esc(r.noiDung)}</small>${r.phanHoi ? `<br><small class="reply">↳ BQT: ${esc(r.phanHoi)}</small>` : ''}` },
      { label: 'Danh mục', render: (r) => `${label(r.danhMuc)}<br><small>${label(r.viTri)}${r.ngayXayRa ? ' · ' + date(r.ngayXayRa) : ''}</small>` },
      { label: 'Người gửi', render: (r) => `${esc(r.nguoiGui)}<br><small>${r.soCan ? 'Căn ' + esc(r.soCan) : ''}</small>` },
      { label: 'Trạng thái', render: (r) => badge(r.trangThai) },
      { label: '', render: (r) => actions(btn('handle', r.id, 'Xử lý', 'primary')) },
    ], rows)}`;
  $('#pGo').onclick = () => feedback(view, { trangThai: $('#pTT').value });
  bind(view, {
    handle: async (id) => {
      const p = rows.find((x) => String(x.id) === id);
      const ok = await formModal('Xử lý phản ánh', [
        { type: 'html', html: `<p><b>${esc(p.tieuDe)}</b><br>${esc(p.noiDung)}</p>` },
        { name: 'trangThai', label: 'Trạng thái', type: 'select', options: ['MOI', 'DANG_XU_LY', 'DA_XU_LY', 'TU_CHOI'], required: true, value: p.trangThai },
        { name: 'phanHoi', label: 'Phản hồi cho cư dân', type: 'textarea', value: p.phanHoi },
      ], { onSubmit: (v) => api('/api/admin/feedback/' + id, { method: 'PUT', body: v }) });
      if (ok) { toast('Đã cập nhật phản ánh'); feedback(view, f); }
    },
  });
}

// ======================= Nội quy / Building rules =======================
async function rules(view) {
  const rows = await api('/api/admin/rules');
  view.innerHTML = `<div class="toolbar"><small class="hint">Nội quy chung của tòa nhà do Ban quản trị soạn; cư dân chỉ được xem. Nội dung chi tiết sẽ bổ sung sau.</small><span class="spacer"></span>
      <button class="btn primary" data-act="add">${icon('plus', 16)} Thêm mục nội quy</button></div>
    <div class="list">${rows.map((r, i) => `<article class="rule"><h3><span class="num">${i + 1}</span>${esc(r.tieuDe)} ${r.hieuLuc ? '' : '<span class="badge muted">Đang ẩn với cư dân</span>'}</h3>
      <p>${esc(r.noiDung)}</p><div class="row-actions">${btn('edit', r.id, 'Sửa')}${btn('del', r.id, 'Xóa', 'danger')}</div></article>`).join('') || '<div class="empty">Chưa có nội quy</div>'}</div>`;
  const form = (r = {}) => [
    { name: 'tieuDe', label: 'Tiêu đề', required: true, value: r.tieuDe, full: true },
    { name: 'noiDung', label: 'Nội dung', type: 'textarea', required: true, value: r.noiDung },
    { name: 'thuTu', label: 'Thứ tự hiển thị', type: 'number', min: 0, step: '1', value: r.thuTu ?? rows.length + 1 },
    { name: 'hieuLuc', label: 'Hiển thị cho cư dân', type: 'checkbox', value: r.hieuLuc ?? true },
  ];
  bind(view, {
    add: async () => { if (await formModal('Thêm mục nội quy', form(), { onSubmit: (v) => api('/api/admin/rules', { method: 'POST', body: v }) })) { toast('Đã thêm'); rules(view); } },
    edit: async (id) => {
      const r = rows.find((x) => String(x.id) === id);
      if (await formModal('Sửa mục nội quy', form(r), { onSubmit: (v) => api('/api/admin/rules/' + id, { method: 'PUT', body: v }) })) { toast('Đã cập nhật'); rules(view); }
    },
    del: async (id) => { if (await confirmBox('Xóa mục nội quy này?')) { await api('/api/admin/rules/' + id, { method: 'DELETE' }); toast('Đã xóa'); rules(view); } },
  });
}

// Mỗi view nhận (view, params): params lấy từ hash, ví dụ #invoices?trangThai=CON_NO
const VIEWS = {
  overview: (v) => overview(v),
  apartments: (v, p) => apartments(v, p),
  people: (v, p) => people(v, p.tab || 'byfloor', p),
  fees: (v) => fees(v),
  invoices: (v, p) => invoices(v, p.tab || 'invoices', { dotThuId: p.dotThuId, trangThai: p.trangThai }),
  vehicles: (v, p) => vehicles(v, p.tab || 'vehicles', { canHoId: p.canHoId }),
  notifications: (v) => notifications(v),
  feedback: (v, p) => feedback(v, { trangThai: p.trangThai }),
  rules: (v) => rules(v),
};

if (user) {
  shell({ user, title: 'Ban quản trị', nav: NAV, onNavigate: (id, view, params) => VIEWS[id](view, params || {}) });
}
