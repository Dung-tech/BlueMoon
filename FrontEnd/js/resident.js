// resident.js — Cổng cư dân / Resident portal
import { api } from './api.js';
import { requireRole } from './auth.js';
import { $, esc, money, num, date, dateTime, label, badge, options, table, toast, shell } from './ui.js';

const user = requireRole('RESIDENT', 'ADMIN');

const NAV = [
  { id: 'apartment', label: 'Thông tin căn hộ', icon: '🏠' },
  { id: 'invoices', label: 'Hóa đơn & Thanh toán', icon: '💳' },
  { id: 'vehicles', label: 'Phương tiện', icon: '🛵' },
  { id: 'notifications', label: 'Thông báo & Phản ánh', icon: '📣' },
];

async function apartment(view) {
  const d = await api('/api/resident/apartment');
  const c = d.canHo;
  view.innerHTML = `
    <div class="stats">
      <div class="stat"><span>Căn hộ</span><strong>${esc(c.soCan)}</strong><small>Tầng ${c.tang} · ${label(c.loaiCan)}</small></div>
      <div class="stat"><span>Diện tích</span><strong>${num(c.dienTich)} m²</strong><small>${badge(c.trangThai)}</small></div>
      <div class="stat"><span>Nhân khẩu</span><strong>${d.thanhVien.length}</strong><small>đang đăng ký cư trú</small></div>
      <div class="stat"><span>Phương tiện</span><strong>${d.phuongTien.length}</strong><small>đang gửi tại tòa nhà</small></div>
    </div>
    <div class="card"><h3>Thành viên hộ</h3>
    ${table([
      { label: 'Họ tên', render: (r) => `<strong>${esc(r.hoTen)}</strong>` },
      { label: 'Quan hệ với chủ hộ', render: (r) => label(r.quanHeChuHo) },
      { label: 'Cư trú', render: (r) => badge(r.loaiCuTru) },
      { label: 'Từ ngày', render: (r) => date(r.tuNgay) },
    ], d.thanhVien)}</div>`;
}

async function invoices(view) {
  const [list, pays] = await Promise.all([api('/api/resident/invoices'), api('/api/resident/payments')]);
  const debt = list.reduce((s, h) => s + Number(h.conNo), 0);
  view.innerHTML = `
    <div class="stats">
      <div class="stat ${debt > 0 ? 'bad' : 'ok'}"><span>Tổng còn nợ</span><strong>${money(debt)}</strong><small>${list.filter((h) => h.trangThai !== 'DA_NOP').length} hóa đơn chưa hoàn tất</small></div>
      <div class="stat"><span>Đã thanh toán</span><strong>${money(pays.reduce((s, p) => s + Number(p.soTien), 0))}</strong><small>${pays.length} giao dịch</small></div>
    </div>
    <p class="hint">Thanh toán tiền mặt tại văn phòng Ban quản trị hoặc chuyển khoản, ghi rõ mã hóa đơn.</p>
    <div class="list">${list.map((h) => `
      <details class="invoice card">
        <summary><div><strong>${esc(h.dotThu)}</strong><br><small><code>${esc(h.maHoaDon)}</code> · Hạn nộp ${date(h.hanNop)}</small></div>
          <span class="spacer"></span><div class="num"><b>${money(h.tongTien)}</b><br><small>Còn nợ ${money(h.conNo)}</small></div>${badge(h.trangThai)}</summary>
        ${table([
          { label: 'Khoản thu', render: (r) => `${esc(r.khoanThu)}${r.moTa ? `<br><small>${esc(r.moTa)}</small>` : ''}` },
          { label: 'Số lượng', cls: 'num', render: (r) => num(r.soLuong) },
          { label: 'Đơn giá', cls: 'num', render: (r) => money(r.donGia) },
          { label: 'Thành tiền', cls: 'num', render: (r) => money(r.thanhTien) },
        ], h.chiTiet)}
      </details>`).join('') || '<div class="empty">Chưa có hóa đơn</div>'}</div>
    <div class="card"><h3>Lịch sử thanh toán</h3>
    ${table([
      { label: 'Thời điểm', render: (r) => dateTime(r.thoiDiem) },
      { label: 'Hóa đơn', render: (r) => `<code>${esc(r.maHoaDon)}</code>` },
      { label: 'Đợt', render: (r) => esc(r.dotThu) },
      { label: 'Số tiền', cls: 'num', render: (r) => money(r.soTien) },
      { label: 'Phương thức', render: (r) => label(r.phuongThuc) },
    ], pays, 'Chưa có thanh toán')}</div>`;
}

async function vehicles(view) {
  const list = await api('/api/resident/vehicles');
  view.innerHTML = `<p class="hint">Phí gửi xe: xe máy 70.000 đ/tháng · ô tô 1.200.000 đ/tháng. Liên hệ Ban quản trị để đăng ký/hủy đăng ký xe.</p>
    ${table([
      { label: 'Biển số', render: (r) => `<strong>${esc(r.bienSo)}</strong>` },
      { label: 'Loại', render: (r) => label(r.loaiXe) },
      { label: 'Hãng', render: (r) => esc(r.hangXe || '') },
      { label: 'Màu', render: (r) => esc(r.mauXe || '') },
      { label: 'Chủ xe', render: (r) => esc(r.chuXe || '') },
      { label: 'Từ ngày', render: (r) => date(r.tuNgay) },
    ], list, 'Chưa đăng ký phương tiện')}`;
}

async function notifications(view) {
  const [notes, fb] = await Promise.all([api('/api/resident/notifications'), api('/api/resident/feedback')]);
  view.innerHTML = `<div class="grid-2">
    <div class="card"><h3>Thông báo từ Ban quản trị</h3><div class="list">
      ${notes.map((t) => `<article class="note"><div class="note-head">${badge(t.loai)}<strong>${esc(t.tieuDe)}</strong><span class="spacer"></span>
        <small>${dateTime(t.createdAt)}</small></div><p>${esc(t.noiDung)}</p></article>`).join('') || '<div class="empty">Chưa có thông báo</div>'}</div></div>
    <div class="card"><h3>Gửi phản ánh</h3>
      <form id="fbForm" class="form-grid">
        <label class="field full"><span>Tiêu đề *</span><input name="tieuDe" required maxlength="200"></label>
        <label class="field full"><span>Danh mục *</span><select name="danhMuc">${options(['KY_THUAT', 'VE_SINH', 'AN_NINH', 'THU_PHI', 'KHAC'], 'KY_THUAT')}</select></label>
        <label class="field full"><span>Nội dung *</span><textarea name="noiDung" rows="4" required maxlength="4000"></textarea></label>
        <div class="form-actions full"><button class="btn primary" type="submit">Gửi phản ánh</button></div>
      </form>
      <h3>Phản ánh của tôi</h3>
      <div class="list">${fb.map((p) => `<article class="note"><div class="note-head">${badge(p.trangThai)}<strong>${esc(p.tieuDe)}</strong>
        <span class="spacer"></span><small>${dateTime(p.createdAt)}</small></div><p>${esc(p.noiDung)}</p>
        ${p.phanHoi ? `<p class="reply">↳ Ban quản trị: ${esc(p.phanHoi)}</p>` : ''}</article>`).join('') || '<div class="empty">Bạn chưa gửi phản ánh nào</div>'}</div>
    </div></div>`;
  $('#fbForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const f = e.target;
    try {
      await api('/api/resident/feedback', { method: 'POST', body: { tieuDe: f.tieuDe.value.trim(), danhMuc: f.danhMuc.value, noiDung: f.noiDung.value.trim() } });
      toast('Đã gửi phản ánh');
      notifications(view);
    } catch (err) {
      toast(err.message, 'bad');
    }
  });
}

const VIEWS = { apartment, invoices, vehicles, notifications };

if (user) {
  shell({ user, title: 'Cổng cư dân', nav: NAV, onNavigate: (id, view) => VIEWS[id](view) });
}
