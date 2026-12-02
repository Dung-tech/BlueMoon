// resident.js — Cổng cư dân / Resident portal
import { api } from './api.js';
import { requireRole } from './auth.js';
import { $, esc, money, num, date, dateTime, label, badge, options, table, toast, shell, groupedLines, formModal, infoModal } from './ui.js';
import { icon } from './icons.js';

const user = requireRole('RESIDENT', 'ADMIN');

const NAV = [
  { id: 'apartment', label: 'Thông tin căn hộ', icon: icon('home') },
  { id: 'invoices', label: 'Hóa đơn & Thanh toán', icon: icon('card') },
  { id: 'vehicles', label: 'Phương tiện', icon: icon('bike') },
  { id: 'funds', label: 'Quỹ đóng góp', icon: icon('heart') },
  { id: 'notifications', label: 'Thông báo', icon: icon('bell') },
  { id: 'feedback', label: 'Phản ánh', icon: icon('megaphone') },
  { id: 'rules', label: 'Nội quy', icon: icon('book') },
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
        ${groupedLines(h.chiTiet)}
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
  const notes = await api('/api/resident/notifications');
  view.innerHTML = `<p class="hint">${notes.length} thông báo · bấm vào tiêu đề để xem nội dung đầy đủ.</p>
    <div class="list">${notes.map((t) => `<details class="note acc-note"><summary>${badge(t.loai)}<strong>${esc(t.tieuDe)}</strong>
      <span class="spacer"></span><small>${dateTime(t.createdAt)}</small></summary>
      <p>${esc(t.noiDung)}</p></details>`).join('') || '<div class="empty">Chưa có thông báo</div>'}</div>`;
}

async function feedback(view) {
  const fb = await api('/api/resident/feedback');
  view.innerHTML = `<div class="grid-2">
    <div class="card"><h3>Gửi phản ánh tới Ban quản trị</h3>
      <p class="hint">Phản ánh chỉ Ban quản trị xem được.</p>
      <form id="fbForm" class="form-grid">
        <label class="field full"><span>Tiêu đề *</span><input name="tieuDe" required maxlength="200"></label>
        <label class="field full"><span>Danh mục *</span><select name="danhMuc">${options(['KY_THUAT', 'VE_SINH', 'AN_NINH', 'THU_PHI', 'KHAC'], 'KY_THUAT')}</select></label>
        <label class="field full"><span>Nội dung *</span><textarea name="noiDung" rows="4" required maxlength="4000"></textarea></label>
        <div class="form-actions full"><button class="btn primary" type="submit">Gửi phản ánh</button></div>
      </form></div>
    <div class="card"><h3>Phản ánh của tôi</h3>
      <div class="list">${fb.map((p) => `<details class="note acc-note"><summary>${badge(p.trangThai)}<strong>${esc(p.tieuDe)}</strong>
        <span class="spacer"></span><small>${dateTime(p.createdAt)}</small></summary><p>${esc(p.noiDung)}</p>
        ${p.phanHoi ? `<p class="reply">↳ Ban quản trị: ${esc(p.phanHoi)}</p>` : ''}</details>`).join('') || '<div class="empty">Bạn chưa gửi phản ánh nào</div>'}</div>
    </div></div>`;
  $('#fbForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const f = e.target;
    try {
      await api('/api/resident/feedback', { method: 'POST', body: { tieuDe: f.tieuDe.value.trim(), danhMuc: f.danhMuc.value, noiDung: f.noiDung.value.trim() } });
      toast('Đã gửi phản ánh');
      feedback(view);
    } catch (err) {
      toast(err.message, 'bad');
    }
  });
}

// ======================= Quỹ đóng góp tự nguyện / Voluntary funds =======================
const QUICK = [10000, 50000, 100000, 200000, 500000];

/** Mã QR giả (ngẫu nhiên theo seed, KHÔNG quét được) / decorative fake QR, not scannable */
function fakeQr(seed) {
  const n = 25;
  let h = 0;
  for (const ch of seed) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  const rnd = () => { h = (h * 1664525 + 1013904223) >>> 0; return h / 2 ** 32; };
  let cells = '';
  for (let y = 0; y < n; y += 1) {
    for (let x = 0; x < n; x += 1) {
      const nearFinder = (x < 8 && y < 8) || (x >= n - 8 && y < 8) || (x < 8 && y >= n - 8);
      let on;
      if (nearFinder) {
        const lx = x < 8 ? x : x - (n - 8) - 1;
        const ly = y < 8 ? y : y - (n - 8) - 1;
        on = lx >= 0 && lx <= 6 && ly >= 0 && ly <= 6 && (lx === 0 || lx === 6 || ly === 0 || ly === 6 || (lx >= 2 && lx <= 4 && ly >= 2 && ly <= 4));
      } else {
        on = rnd() > 0.52;
      }
      if (on) cells += `<rect x="${x}" y="${y}" width="1" height="1"/>`;
    }
  }
  return `<svg class="qr-svg" viewBox="0 0 ${n} ${n}" shape-rendering="crispEdges" role="img" aria-label="Mã QR mô phỏng, không quét được">${cells}</svg>`;
}

/** Bước "thanh toán giả lập": hiện mã QR / thông tin chuyển khoản mô phỏng rồi mới ghi nhận đóng góp */
async function payFlow(fund, amount, method) {
  const soCan = user.soCan || '';
  const pay = method === 'QR'
    ? `${fakeQr(fund.maDot + soCan + amount)}<p class="hint" style="text-align:center">Mã QR minh họa (không quét được) — mô phỏng, không có tiền được chuyển thật.</p>`
    : `<dl class="kv"><dt>Ngân hàng</dt><dd>BlueMoon Demo Bank</dd><dt>Số tài khoản</dt><dd><code>0000 1234 5678</code></dd><dt>Nội dung</dt><dd><code>QUY ${esc(fund.maDot)} ${esc(soCan)}</code></dd></dl>
       <p class="hint">Thông tin chuyển khoản mô phỏng — không có tiền được chuyển thật.</p>`;
  return formModal('Thanh toán đóng góp (mô phỏng)', [
    { type: 'html', html: `<p>Đóng góp <strong>${money(amount)}</strong> vào <strong>${esc(fund.ten)}</strong> bằng <strong>${label(method)}</strong>.</p>${pay}` },
  ], { submitText: 'Tôi đã thanh toán', onSubmit: () => api(`/api/resident/funds/${fund.dotThuId}/contribute`, { method: 'POST', body: { soTien: amount, phuongThuc: method } }) });
}

async function funds(view) {
  const list = await api('/api/resident/funds');
  const history = await Promise.all(list.map((f) => api(`/api/resident/funds/${f.dotThuId}/contributions`)));
  view.innerHTML = list.length ? `<p class="hint">Quỹ đóng góp là hoạt động tự nguyện do Ban quản trị phát động. Bạn tự chọn quỹ và số tiền, có thể đóng góp nhiều lần.</p>
    <div class="fund-grid">${list.map((f, i) => `<div class="card fund-card" data-fund="${f.dotThuId}">
      <h3>${icon('heart', 20)} ${esc(f.ten)}</h3>
      <p class="hint">${date(f.tuNgay)} – ${date(f.denNgay)} · tối thiểu ${money(f.mucToiThieu)} mỗi lần</p>
      <div class="fund-total"><div><span class="muted">Căn hộ đã đóng góp</span><strong>${money(f.daDongGop)}</strong></div>
        <div><span class="muted">Số lần</span><strong>${f.soLanDong}</strong></div></div>
      <form class="fund-form">
        <label class="field"><span>Số tiền đóng góp (đ)</span><input name="soTien" type="number" min="${f.mucToiThieu}" step="1000" required value="${f.mucGoiY}"></label>
        <div class="quick-amounts">${QUICK.map((a) => `<button type="button" data-amt="${a}">${num(a)}</button>`).join('')}</div>
        <div class="method-pick"><label><input type="radio" name="pt" value="QR" checked> ${icon('qr', 18)} Mã QR</label>
          <label><input type="radio" name="pt" value="CHUYEN_KHOAN"> ${icon('bank', 18)} Chuyển khoản</label></div>
        <p class="sim-note">${icon('info', 16)}<span>Thanh toán giả lập: hệ thống chỉ sinh mã giao dịch mô phỏng, không có tiền thật được chuyển.</span></p>
        <button class="btn primary big" type="submit">${icon('heart', 16)} Đóng góp</button>
      </form>
      <h4>Lịch sử đóng góp của căn hộ</h4>
      ${table([
        { label: 'Thời điểm', render: (r) => dateTime(r.thoiDiem) },
        { label: 'Số tiền', cls: 'num', render: (r) => money(r.soTien) },
        { label: 'Hình thức', render: (r) => label(r.phuongThuc) },
        { label: 'Mã giao dịch', render: (r) => `<span class="txn">${esc(r.maGiaoDich || '')}</span>` },
      ], history[i], 'Căn hộ chưa đóng góp lần nào')}
    </div>`).join('')}</div>` : '<div class="empty">Hiện chưa có quỹ nào đang mở. Ban quản trị sẽ thông báo khi phát động quỹ mới.</div>';
  view.querySelectorAll('.fund-card').forEach((card, i) => {
    const f = list[i];
    const form = card.querySelector('form');
    card.querySelectorAll('[data-amt]').forEach((b) => b.addEventListener('click', () => {
      form.soTien.value = b.dataset.amt;
      card.querySelectorAll('[data-amt]').forEach((x) => x.classList.toggle('on', x === b));
    }));
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const amount = Number(form.soTien.value);
      if (!Number.isInteger(amount) || amount < Number(f.mucToiThieu)) { toast(`Số tiền tối thiểu là ${money(f.mucToiThieu)}`, 'bad'); return; }
      const res = await payFlow(f, amount, form.pt.value);
      if (res && res.thanhToan) {
        infoModal('Cảm ơn bạn đã đóng góp', `<p>Đã ghi nhận <strong>${money(res.thanhToan.soTien)}</strong> cho <strong>${esc(f.ten)}</strong>.</p>
          <p>Mã giao dịch (mô phỏng): <span class="txn">${esc(res.thanhToan.maGiaoDich)}</span></p>
          <p class="hint">Tổng căn hộ đã đóng góp: ${money(res.quy.daDongGop)} (${res.quy.soLanDong} lần).</p>`);
        funds(view);
      }
    });
  });
}

// ======================= Nội quy / Building rules (chỉ xem) =======================
async function rules(view) {
  const rows = await api('/api/resident/rules');
  view.innerHTML = `<p class="hint">Nội quy chung của tòa nhà do Ban quản trị ban hành. Bạn chỉ có thể xem.</p>
    <div class="list">${rows.map((r, i) => `<article class="rule"><h3><span class="num">${i + 1}</span>${esc(r.tieuDe)}</h3><p>${esc(r.noiDung)}</p></article>`).join('') || '<div class="empty">Chưa có nội quy</div>'}</div>`;
}

const VIEWS = { apartment, invoices, vehicles, funds, notifications, feedback, rules };

if (user) {
  shell({ user, title: 'Cổng cư dân', nav: NAV, onNavigate: (id, view) => VIEWS[id](view) });
}
