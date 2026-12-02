// resident.js — Cổng cư dân / Resident portal
import { api, openFile } from './api.js';
import { requireRole } from './auth.js';
import { $, esc, money, num, date, dateTime, label, badge, options, table, toast, shell, groupedLines, formModal, infoModal, confirmBox, clearFieldErrors, showFieldErrors } from './ui.js';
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

const FILE_ACCEPT = '.pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg';
const today = () => new Date().toISOString().slice(0, 10);

/** Gửi yêu cầu xe (multipart: có thể kèm tệp biểu mẫu) / submit a vehicle request */
function sendVehicleRequest(v, extra = {}) {
  const fd = new FormData();
  const all = { ...v, ...extra };
  Object.entries(all).forEach(([k, val]) => { if (val !== null && val !== undefined && val !== '' && k !== 'tep') fd.append(k, val); });
  if (all.tep) fd.append('tep', all.tep);
  return api('/api/resident/vehicle-requests', { method: 'POST', body: fd });
}

async function vehicles(view) {
  const [list, reqs, apt] = await Promise.all([api('/api/resident/vehicles'), api('/api/resident/vehicle-requests'), api('/api/resident/apartment')]);
  const pendingByVehicle = new Set(reqs.filter((r) => r.trangThai === 'CHO_DUYET' && r.dangKyXeId).map((r) => r.dangKyXeId));
  const pending = reqs.filter((r) => r.trangThai === 'CHO_DUYET');
  const recent = reqs.slice(0, 5);
  const older = reqs.slice(5);
  const reqCard = (r) => `<li class="rq-mine st-${r.trangThai}">
      <div class="grow"><strong>${esc(r.bienSo || '—')}</strong> <span class="badge info">${label(r.loaiYeuCau)}</span> ${badge(r.trangThai)}
        <small>${dateTime(r.createdAt)}${r.coTep ? ' · có biểu mẫu đính kèm' : ''}${r.ghiChu ? ' · ' + esc(r.ghiChu) : ''}</small>
        ${r.lyDoTuChoi ? `<small class="rq-reason">${icon('info', 13)} Lý do từ chối: ${esc(r.lyDoTuChoi)}</small>` : ''}
        ${r.trangThai === 'DA_DUYET' && r.ngayDuyet ? `<small>Được duyệt ${dateTime(r.ngayDuyet)}</small>` : ''}</div>
      ${r.coTep ? `<button class="icon-btn sm" data-act="file" data-id="${r.id}" title="Xem biểu mẫu đã tải lên" aria-label="Xem biểu mẫu">${icon('file', 16)}</button>` : ''}
      ${r.trangThai === 'CHO_DUYET' ? `<button class="btn ghost sm" data-act="withdraw" data-id="${r.id}">Rút lại</button>` : ''}</li>`;

  view.innerHTML = `<div class="callout">${icon('info', 18)}<div>Phí gửi xe: xe máy 70.000 đ/tháng · ô tô 1.200.000 đ/tháng.
      Đăng ký mới, gia hạn hoặc hủy xe đều cần <strong>Ban quản trị duyệt</strong> mới có hiệu lực; gia hạn phải đính kèm biểu mẫu đã điền (PDF/PNG/JPG, ≤ 2 MB).</div></div>
    <div class="toolbar"><strong>${list.length} xe đang đăng ký</strong>${pending.length ? `<span class="badge warn">${pending.length} yêu cầu chờ duyệt</span>` : ''}
      <span class="spacer"></span><button class="btn primary" data-act="new">${icon('plus', 15)} Đăng ký xe mới</button></div>
    <div class="veh-grid">${list.map((r) => `<article class="veh-card">
        <div class="veh-top"><span class="veh-ic ${r.loaiXe}">${icon(r.loaiXe === 'O_TO' ? 'car' : 'bike', 20)}</span>
          <div class="grow"><strong>${esc(r.bienSo)}</strong><small>${label(r.loaiXe)}${r.hangXe ? ' · ' + esc(r.hangXe) : ''}${r.mauXe ? ' · ' + esc(r.mauXe) : ''}</small></div></div>
        <dl class="rq-meta"><dt>Chủ xe</dt><dd>${esc(r.chuXe || '—')}</dd><dt>Đăng ký từ</dt><dd>${date(r.tuNgay)}</dd>
          <dt>Hiệu lực đến</dt><dd>${r.hetHan ? date(r.hetHan) : 'Chưa ghi nhận gia hạn'}</dd></dl>
        <div class="veh-actions">${pendingByVehicle.has(r.id) ? `<span class="badge warn">${icon('clock', 12)} Đang chờ duyệt</span>`
          : `<button class="btn ghost sm" data-act="renew" data-id="${r.id}">${icon('upload', 14)} Gia hạn</button><button class="btn danger sm" data-act="cancel" data-id="${r.id}">Hủy đăng ký</button>`}</div>
      </article>`).join('') || '<div class="empty">Chưa đăng ký phương tiện</div>'}</div>
    <div class="card"><h3>Yêu cầu của tôi</h3>
      ${reqs.length ? `<ul class="dr-list">${recent.map(reqCard).join('')}</ul>
        ${older.length ? `<details class="dr-hist"><summary>Xem thêm ${older.length} yêu cầu cũ hơn</summary><ul class="dr-list">${older.map(reqCard).join('')}</ul></details>` : ''}`
        : '<div class="empty">Bạn chưa gửi yêu cầu nào</div>'}</div>`;

  const byId = (id) => list.find((x) => String(x.id) === id);
  const done = (msg) => { toast(msg); return vehicles(view); };
  view.onclick = async (e) => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    try {
      switch (b.dataset.act) {
        case 'new': {
          const ok = await formModal('Đăng ký xe mới', [
            { name: 'bienSo', label: 'Biển số', required: true, placeholder: 'VD: 29B1-123.45' },
            { name: 'loaiXe', label: 'Loại xe', type: 'select', options: ['XE_MAY', 'O_TO'], required: true, value: 'XE_MAY' },
            { name: 'hangXe', label: 'Hãng xe' }, { name: 'mauXe', label: 'Màu' },
            { name: 'cuDanId', label: 'Chủ xe (thành viên của hộ)', type: 'select', options: apt.thanhVien.map((m) => [m.cuDanId, m.hoTen]), full: true },
            { name: 'ghiChu', label: 'Ghi chú cho Ban quản trị', full: true },
            { name: 'tep', label: 'Biểu mẫu / giấy tờ xe (không bắt buộc)', type: 'file', accept: FILE_ACCEPT, full: true, hint: 'PDF, PNG hoặc JPG, tối đa 2 MB' },
          ], { submitText: 'Gửi yêu cầu', onSubmit: (v) => sendVehicleRequest(v, { loaiYeuCau: 'DANG_KY_MOI' }) });
          if (ok) await done('Đã gửi yêu cầu — chờ Ban quản trị duyệt');
          break;
        }
        case 'renew': {
          const x = byId(b.dataset.id);
          const ok = await formModal(`Gia hạn xe ${x.bienSo}`, [
            { type: 'html', html: '<p class="hint">Điền biểu mẫu gia hạn gửi xe (nhận tại văn phòng Ban quản trị), chụp hoặc quét rồi tải lên.</p>' },
            { name: 'tep', label: 'Biểu mẫu gia hạn đã điền', type: 'file', accept: FILE_ACCEPT, required: true, full: true, hint: 'PDF, PNG hoặc JPG, tối đa 2 MB' },
            { name: 'ghiChu', label: 'Ghi chú', full: true },
          ], { submitText: 'Gửi yêu cầu gia hạn', onSubmit: (v) => sendVehicleRequest(v, { loaiYeuCau: 'GIA_HAN', dangKyXeId: x.id }) });
          if (ok) await done('Đã gửi yêu cầu gia hạn — chờ duyệt');
          break;
        }
        case 'cancel': {
          const x = byId(b.dataset.id);
          const ok = await formModal(`Hủy đăng ký xe ${x.bienSo}`, [
            { type: 'html', html: '<p>Xe vẫn được tính phí cho tới khi Ban quản trị duyệt yêu cầu hủy.</p>' },
            { name: 'ghiChu', label: 'Lý do / ghi chú', full: true },
          ], { submitText: 'Gửi yêu cầu hủy', onSubmit: (v) => sendVehicleRequest(v, { loaiYeuCau: 'HUY', dangKyXeId: x.id }) });
          if (ok) await done('Đã gửi yêu cầu hủy — chờ duyệt');
          break;
        }
        case 'withdraw':
          if (await confirmBox('Rút lại yêu cầu này?')) {
            await api(`/api/resident/vehicle-requests/${b.dataset.id}/cancel`, { method: 'POST' });
            await done('Đã rút lại yêu cầu');
          }
          break;
        case 'file':
          await openFile(`/api/resident/vehicle-requests/${b.dataset.id}/file`);
          break;
        default:
      }
    } catch (err) {
      toast(err.message, 'bad');
    }
  };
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
      <p class="hint">Phản ánh chỉ Ban quản trị xem được. Hãy mô tả cụ thể (ở đâu, chuyện gì, khi nào) để được xử lý nhanh; phản ánh không hợp lệ sẽ không được lưu.</p>
      <form id="fbForm" class="form-grid" novalidate>
        <label class="field" data-field="danhMuc"><span>Danh mục *</span><select name="danhMuc">${options(['KY_THUAT', 'VE_SINH', 'AN_NINH', 'THU_PHI', 'KHAC'], '', '— Chọn danh mục —')}</select></label>
        <label class="field" data-field="viTri"><span>Vị trí xảy ra *</span><select name="viTri">${options(['TRONG_CAN_HO', 'HANH_LANG', 'THANG_MAY', 'HAM_XE', 'SANH_CHUNG', 'KHAC'], '', '— Chọn vị trí —')}</select></label>
        <label class="field full" data-field="tieuDe"><span>Tiêu đề *</span><input name="tieuDe" maxlength="200" placeholder="VD: Đèn hành lang tầng 12 bị hỏng"></label>
        <label class="field full" data-field="noiDung"><span>Nội dung *</span><textarea name="noiDung" rows="5" maxlength="2000" placeholder="Mô tả cụ thể sự việc, mức độ ảnh hưởng…"></textarea><small class="field-hint" id="fbCount">0 / 2000</small></label>
        <label class="field" data-field="ngayXayRa"><span>Ngày xảy ra (không bắt buộc)</span><input name="ngayXayRa" type="date" max="${today()}"></label>
        <div class="form-error full" id="fbErr" hidden></div>
        <div class="form-actions full"><button class="btn primary" type="submit">Gửi phản ánh</button></div>
      </form></div>
    <div class="card"><h3>Phản ánh của tôi</h3>
      <div class="list">${fb.map((p) => `<details class="note acc-note"><summary>${badge(p.trangThai)}<strong>${esc(p.tieuDe)}</strong>
        <span class="spacer"></span><small>${dateTime(p.createdAt)}</small></summary>
        <p class="hint">${label(p.danhMuc)} · ${label(p.viTri)}${p.ngayXayRa ? ' · xảy ra ' + date(p.ngayXayRa) : ''}</p><p>${esc(p.noiDung)}</p>
        ${p.phanHoi ? `<p class="reply">↳ Ban quản trị: ${esc(p.phanHoi)}</p>` : ''}</details>`).join('') || '<div class="empty">Bạn chưa gửi phản ánh nào</div>'}</div>
    </div></div>`;
  const f = $('#fbForm');
  const errBox = $('#fbErr');
  f.noiDung.addEventListener('input', () => { $('#fbCount').textContent = `${f.noiDung.value.length} / 2000`; });
  f.addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = f.querySelector('[type=submit]');
    btn.disabled = true;
    errBox.hidden = true;
    clearFieldErrors(f);
    try {
      await api('/api/resident/feedback', { method: 'POST', body: {
        danhMuc: f.danhMuc.value, viTri: f.viTri.value, tieuDe: f.tieuDe.value.trim(), noiDung: f.noiDung.value.trim(), ngayXayRa: f.ngayXayRa.value,
      } });
      toast('Đã gửi phản ánh');
      feedback(view);
    } catch (err) {
      errBox.hidden = false;
      if (err.status === 422 && showFieldErrors(f, err)) errBox.textContent = 'Phản ánh chưa được gửi (chưa lưu). Vui lòng sửa các ô được đánh dấu rồi gửi lại.';
      else errBox.textContent = err.message; // 429: gửi quá nhanh; lỗi khác
      toast(err.status === 429 ? 'Bạn gửi quá nhanh, vui lòng thử lại sau' : 'Phản ánh chưa được gửi', 'bad');
      btn.disabled = false;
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
