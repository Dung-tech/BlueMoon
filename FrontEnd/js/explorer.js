// explorer.js — Bộ duyệt căn hộ dùng chung: chọn tầng → lưới thẻ căn hộ → ngăn chi tiết bên phải.
// Shared apartment explorer: floor selector → grid of apartment cards → right-hand detail drawer.
// Mẫu thiết kế tham khảo / design references: unit-availability floor maps (REMS, Nana UI Unit Map, PG Master),
// master–detail drawer pattern (PatternFly, UL Design System): xem docs/05-UX-Research.md.
import { esc, date, dateTime, label, badge, num, money, toast, fieldHtml, showFieldErrors, clearFieldErrors } from './ui.js';
import { icon } from './icons.js';

const norm = (s) => String(s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase();
const natural = (a, b) => String(a).localeCompare(String(b), 'vi', { numeric: true });
const initials = (name) => String(name || '?').trim().split(/\s+/).slice(-2).map((w) => w[0]).join('').toUpperCase();
const STATUS = [['ALL', 'Tất cả'], ['DANG_O', 'Đang ở'], ['CHO_THUE', 'Cho thuê'], ['TRONG', 'Trống']];
const MAX_SEARCH_RESULTS = 60;

/**
 * mode: 'people' | 'vehicles' | 'apartments'
 * aptFields(apt): các ô của biểu mẫu sửa căn hộ ngay trong ngăn chi tiết (mode 'apartments')
 * loadData(): Promise<{apts, residencies, vehicles, accounts, moveOuts?, requests?}>
 * onAction(action, payload): Promise<boolean> — trả true nếu dữ liệu đã đổi (explorer tự tải lại).
 */
export async function mountExplorer(root, { mode, params = {}, loadData, onAction, aptFields = () => [] }) {
  let data = await loadData();
  let idx;
  const st = { tang: Number(params.tang) || null, q: params.q || '', status: 'ALL', loai: '', editing: false, onlyVehicles: false, sel: params.canHoId ? Number(params.canHoId) : null };

  function index() {
    const by = (rows, key) => rows.reduce((m, r) => (m.get(r[key]) ? m.get(r[key]).push(r) : m.set(r[key], [r]), m), new Map());
    idx = {
      members: by(data.residencies, 'canHoId'),
      vehicles: by(data.vehicles, 'canHoId'),
      account: new Map(data.accounts.filter((a) => a.canHoId).map((a) => [a.canHoId, a])),
      moveOuts: by(data.moveOuts || [], 'canHoId'),
      pending: by((data.requests || []).filter((r) => r.trangThai === 'CHO_DUYET'), 'canHoId'),
      apt: new Map(data.apts.map((c) => [c.id, c])),
      floors: new Map(),
      debt: new Map(),
    };
    for (const h of data.invoices || []) {
      if (!(Number(h.conNo) > 0)) continue;
      const e = idx.debt.get(h.canHoId) || { total: 0, list: [] };
      e.total += Number(h.conNo);
      e.list.push(h);
      idx.debt.set(h.canHoId, e);
    }
    for (const c of data.apts) {
      if (!idx.floors.has(c.tang)) idx.floors.set(c.tang, []);
      idx.floors.get(c.tang).push(c);
    }
    idx.floors.forEach((list) => list.sort((a, b) => natural(a.soCan, b.soCan)));
  }
  const membersOf = (c) => idx.members.get(c.id) || [];
  const vehiclesOf = (c) => idx.vehicles.get(c.id) || [];
  const moveOutsOf = (c) => idx.moveOuts.get(c.id) || [];
  const pendingOf = (c) => idx.pending.get(c.id) || [];
  const headOf = (c) => membersOf(c).find((m) => m.laChuHo);
  const debtOf = (c) => idx.debt.get(c.id);
  const compact = (v) => (v >= 1e6 ? (v / 1e6).toFixed(1).replace('.0', '') + ' tr' : Math.max(1, Math.round(v / 1e3)) + ' k');

  index();
  if (st.sel && idx.apt.get(st.sel)) st.tang = idx.apt.get(st.sel).tang;
  if (!st.tang) {
    st.tang = [...idx.floors.keys()].sort((a, b) => a - b).find((t) => idx.floors.get(t).some((c) => membersOf(c).length)) || 1;
  }

  root.innerHTML = `<div class="explorer mode-${mode}">
    <div class="ex-main">
      <div class="ex-tools">
        <label class="search"><span class="search-ic">${icon('search', 16)}</span>
          <input id="exQ" type="search" autocomplete="off" placeholder="Tìm số căn, chủ hộ, thành viên${mode === 'vehicles' ? ', biển số' : ''}${mode === 'apartments' ? ', ghi chú' : ''}…" value="${esc(st.q)}"></label>
        <div class="seg" id="exSeg" role="group" aria-label="Lọc theo trạng thái"></div>
        ${mode === 'vehicles' ? '<label class="check"><input type="checkbox" id="exVeh"> Chỉ căn có xe</label>' : ''}
        ${mode === 'apartments' ? `<select id="exLoai" aria-label="Lọc theo loại căn"><option value="">Tất cả loại căn</option>${['KIOT', 'DICH_VU', 'CAN_HO', 'PENTHOUSE'].map((k) => `<option value="${k}">${label(k)}</option>`).join('')}</select>
          <span class="spacer"></span><button type="button" class="btn primary" data-ex="addApt">${icon('plus', 15)} Thêm căn hộ</button>` : ''}
      </div>
      <div class="floor-chips" id="exChips" role="group" aria-label="Chọn tầng"></div>
      <div class="ex-summary" id="exSummary"></div>
      <div class="apt-grid" id="exGrid"></div>
    </div>
    <aside class="drawer" id="exDrawer" role="complementary" hidden></aside>
  </div>`;
  const $q = (s) => root.querySelector(s);

  // ---------- Vùng hiển thị / render regions ----------
  const visibleApts = () => {
    const kw = norm(st.q.trim());
    let list;
    if (kw) {
      list = data.apts.filter((c) => {
        const hay = [c.soCan, c.ghiChu, ...membersOf(c).map((m) => m.hoTen), ...vehiclesOf(c).map((v) => v.bienSo + ' ' + (v.chuXe || ''))];
        return norm(hay.join(' ')).includes(kw);
      });
    } else {
      list = idx.floors.get(st.tang) || [];
    }
    return st.loai ? list.filter((c) => c.loaiCan === st.loai) : list;
  };
  const passFilters = (c) => (st.status === 'ALL' || c.trangThai === st.status) && (!st.onlyVehicles || vehiclesOf(c).length > 0);

  function renderSeg() {
    const base = visibleApts();
    $q('#exSeg').innerHTML = STATUS.map(([k, text]) => {
      const n = k === 'ALL' ? base.length : base.filter((c) => c.trangThai === k).length;
      return `<button type="button" class="${st.status === k ? 'on' : ''}" data-status="${k}">${text}<small>${n}</small></button>`;
    }).join('');
  }

  function renderChips() {
    const searching = Boolean(st.q.trim());
    $q('#exChips').innerHTML = [...idx.floors.keys()].sort((a, b) => a - b).map((t) => {
      const list = idx.floors.get(t);
      const used = list.filter((c) => c.trangThai !== 'TRONG').length;
      const veh = list.reduce((s, c) => s + vehiclesOf(c).length, 0);
      const ratio = Math.round((used / list.length) * 100);
      const tip = `Tầng ${t}: ${used}/${list.length} căn đang sử dụng${veh ? ' · ' + veh + ' xe' : ''}`;
      return `<button type="button" class="chip ${!searching && t === st.tang ? 'on' : ''} ${used ? '' : 'empty'}" data-floor="${t}" title="${tip}" aria-label="${tip}" ${!searching && t === st.tang ? 'aria-current="true"' : ''}>
        <span>${t}</span><i style="--w:${ratio}%"></i></button>`;
    }).join('');
  }

  function cardHtml(c, showFloor) {
    const members = membersOf(c);
    const veh = vehiclesOf(c);
    const head = headOf(c);
    const xm = veh.filter((v) => v.loaiXe === 'XE_MAY').length;
    const ot = veh.length - xm;
    const acc = idx.account.get(c.id);
    const vacant = c.trangThai === 'TRONG';
    const nobody = !members.length;
    const who = head ? `<span class="head">${icon('crown', 14)}<span>${esc(head.hoTen)}</span></span>`
      : `<span class="head none">${nobody ? (vacant ? 'Chưa có cư dân' : esc(c.ghiChu || 'Không có cư dân')) : 'Chưa có chủ hộ'}</span>`;
    const chips = `<span class="m m-people" title="${members.length} nhân khẩu">${icon('users', 14)}${members.length}</span>
      <span class="m m-veh" title="${xm} xe máy">${icon('bike', 14)}${xm}</span>
      <span class="m m-veh" title="${ot} ô tô">${icon('car', 14)}${ot}</span>
      ${acc ? `<span class="m acc" title="Đã có tài khoản đăng nhập">${icon('key', 13)}</span>` : ''}
      ${debtOf(c) ? `<span class="m m-debt" title="Còn nợ ${money(debtOf(c).total)} (${debtOf(c).list.length} hóa đơn)">${icon('card', 13)}${compact(debtOf(c).total)}</span>` : ''}
      ${pendingOf(c).length ? `<span class="m m-pend" title="${pendingOf(c).length} yêu cầu xe chờ duyệt">${icon('clock', 13)}${pendingOf(c).length}</span>` : ''}`;
    return `<button type="button" class="apt-card st-${c.trangThai} ${vacant ? 'is-vacant' : ''} ${st.sel === c.id ? 'sel' : ''}" data-apt="${c.id}" aria-pressed="${st.sel === c.id}">
      <span class="apt-top"><strong>${esc(c.soCan)}</strong><span class="pill st-${c.trangThai}">${label(c.trangThai)}</span></span>
      <span class="apt-sub">${showFloor ? 'Tầng ' + c.tang + ' · ' : ''}${num(c.dienTich)} m² · ${label(c.loaiCan)}</span>
      ${who}
      ${mode === 'apartments' && c.ghiChu && (vacant || !nobody) ? `<span class="apt-note" title="${esc(c.ghiChu)}">${esc(c.ghiChu)}</span>` : ''}
      <span class="apt-meta">${chips}</span>
    </button>`;
  }

  function renderGrid() {
    const searching = Boolean(st.q.trim());
    const base = visibleApts();
    const list = base.filter(passFilters);
    const shown = searching ? list.slice(0, MAX_SEARCH_RESULTS) : list;
    const people = list.reduce((s, c) => s + membersOf(c).length, 0);
    const veh = list.reduce((s, c) => s + vehiclesOf(c).length, 0);
    $q('#exSummary').innerHTML = (searching
      ? `<span><strong>${list.length}</strong> kết quả cho “${esc(st.q.trim())}” · toàn tòa nhà${list.length > shown.length ? ` (hiển thị ${shown.length} đầu tiên)` : ''}</span>`
      : `<span><strong>Tầng ${st.tang}</strong> · ${list.length}/${base.length} căn · ${people} nhân khẩu · ${veh} phương tiện</span>`)
      + '<span class="legend"><i></i>Thanh dưới số tầng: tỷ lệ căn đang sử dụng</span>';
    $q('#exGrid').innerHTML = shown.map((c) => cardHtml(c, searching)).join('')
      || '<div class="empty">Không có căn hộ phù hợp bộ lọc</div>';
  }

  // ---------- Ngăn chi tiết / detail drawer ----------
  function renderDrawer(focus = false) {
    const el = $q('#exDrawer');
    const c = st.sel ? idx.apt.get(st.sel) : null;
    root.querySelector('.explorer').classList.toggle('has-drawer', Boolean(c));
    if (!c) { el.hidden = true; el.innerHTML = ''; return; }
    if (mode === 'apartments') return renderAptDrawer(el, c, focus);
    const members = membersOf(c);
    const veh = vehiclesOf(c);
    const head = headOf(c);
    const acc = idx.account.get(c.id);

    const accountSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('key', 15)} Tài khoản đăng nhập</h4></div>
      ${acc ? `<dl class="kv"><dt>Tên đăng nhập</dt><dd><strong>${esc(acc.tenDangNhap)}</strong></dd>
          <dt>Trạng thái</dt><dd>${acc.kichHoat ? '<span class="badge ok">Hoạt động</span>' : '<span class="badge bad">Khóa</span>'}${acc.mustChangePassword ? ' <span class="badge warn">Chờ đổi mật khẩu</span>' : ''}</dd>
          <dt>Đăng nhập gần nhất</dt><dd>${acc.lanDangNhapCuoi ? dateTime(acc.lanDangNhapCuoi) : 'Chưa đăng nhập'}</dd></dl>
        <div class="dr-actions"><button class="btn ghost sm" data-ex="reset" data-id="${acc.id}">${icon('key', 14)} Cấp lại mật khẩu</button></div>`
      : head ? `<p class="hint">Căn hộ chưa có tài khoản. Tên đăng nhập sẽ là <strong>${esc(c.soCan)}</strong>, mật khẩu tạm do hệ thống sinh.</p>
          <div class="dr-actions"><button class="btn primary sm" data-ex="grant" data-apt="${c.id}">${icon('key', 14)} Cấp tài khoản cho chủ hộ</button></div>`
        : '<p class="hint">Cần đăng ký chủ hộ cho căn hộ trước khi cấp tài khoản.</p>'}</section>`;

    const membersSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('users', 15)} Thành viên <span class="count">${members.length}</span></h4>
        <button class="btn ghost sm" data-ex="addMember" data-apt="${c.id}">${icon('plus', 14)} Thêm</button></div>
      ${members.length ? `<ul class="dr-list">${members.map((m) => `<li>
          <span class="avatar ${m.laChuHo ? 'head' : ''}">${esc(initials(m.hoTen))}</span>
          <div class="grow"><strong>${esc(m.hoTen)}</strong>${m.laChuHo ? ` <span class="badge ok">Chủ hộ</span>` : ''}
            <small>${label(m.quanHeChuHo)} · ${label(m.loaiCuTru)} · từ ${date(m.tuNgay)}</small></div>
          <button class="icon-btn sm" data-ex="endMember" data-id="${m.id}" title="Kết thúc cư trú" aria-label="Kết thúc cư trú ${esc(m.hoTen)}">${icon('logout', 16)}</button></li>`).join('')}</ul>`
        : '<div class="dr-empty">Chưa có cư dân đang cư trú</div>'}</section>`;

    const pend = pendingOf(c);
    const pendSec = pend.length ? `<section class="dr-sec dr-pend"><div class="dr-sec-h"><h4>${icon('clock', 15)} Yêu cầu xe chờ duyệt <span class="count">${pend.length}</span></h4></div>
      <ul class="dr-list">${pend.map((r) => `<li><span class="veh-ic ${r.loaiXe || ''}">${icon(r.loaiXe === 'O_TO' ? 'car' : 'bike', 18)}</span>
        <div class="grow"><strong>${esc(r.bienSo || '—')}</strong> <span class="badge info">${label(r.loaiYeuCau)}</span>${r.coTep ? ` <button class="link-btn" data-ex="reqFile" data-id="${r.id}">${icon('file', 13)} Biểu mẫu</button>` : ''}
          <small>${esc(r.nguoiGui || '')} · ${dateTime(r.createdAt)}</small></div>
        <button class="btn primary sm" data-ex="approveReq" data-id="${r.id}">Duyệt</button>
        <button class="btn danger sm" data-ex="rejectReq" data-id="${r.id}">Từ chối</button></li>`).join('')}</ul></section>` : '';

    const vehSec = pendSec + `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('bike', 15)} Phương tiện <span class="count">${veh.length}</span></h4>
        <button class="btn ghost sm" data-ex="addVehicle" data-apt="${c.id}">${icon('plus', 14)} Đăng ký xe</button></div>
      ${veh.length ? `<ul class="dr-list">${veh.map((v) => `<li>
          <span class="veh-ic ${v.loaiXe}">${icon(v.loaiXe === 'O_TO' ? 'car' : 'bike', 18)}</span>
          <div class="grow"><strong>${esc(v.bienSo)}</strong> <span class="badge">${label(v.loaiXe)}</span>
            <small>${[v.hangXe, v.mauXe, v.chuXe ? 'Chủ xe: ' + v.chuXe : null].filter(Boolean).map(esc).join(' · ') || '—'} · từ ${date(v.tuNgay)}</small></div>
          <button class="icon-btn sm" data-ex="editVehicle" data-id="${v.id}" title="Sửa" aria-label="Sửa xe ${esc(v.bienSo)}">${icon('pencil', 16)}</button>
          <button class="icon-btn sm danger" data-ex="endVehicle" data-id="${v.id}" title="Hủy đăng ký" aria-label="Hủy đăng ký xe ${esc(v.bienSo)}">${icon('trash', 16)}</button></li>`).join('')}</ul>`
        : '<div class="dr-empty">Chưa đăng ký phương tiện</div>'}</section>`;

    // Chuyển đi + lịch sử / move-out + history
    const nothing = !members.length && !veh.length && !acc;
    const outs = moveOutsOf(c);
    const moveSec = `<section class="dr-sec dr-danger"><div class="dr-sec-h"><h4>${icon('door', 15)} Chuyển đi / Trả căn</h4></div>
      ${nothing ? '<p class="hint">Căn hộ đang trống, không có gì để kết thúc.</p>'
        : '<p class="hint">Kết thúc cư trú và xe, xóa tài khoản đăng nhập, đưa căn về “Trống”. Hóa đơn và thanh toán vẫn được giữ theo căn hộ.</p>'}
      <div class="dr-actions"><button class="btn danger sm" data-ex="moveOut" data-apt="${c.id}" ${nothing ? 'disabled' : ''}>${icon('door', 14)} Chuyển đi…</button></div>
      ${outs.length ? `<details class="dr-hist"><summary>${icon('history', 14)} Lịch sử chuyển đi <span class="count">${outs.length}</span></summary>
        <ul class="dr-list">${outs.map((o) => `<li class="mo ${o.daAnDanh ? 'anon' : ''}">
          <div class="grow"><strong>${date(o.ngayChuyenDi)}</strong> · ${esc(o.tenChuHo || '—')}
            ${o.xacNhanNo === 'BAO_LUU_NO' ? `<span class="badge warn" title="${esc(o.ghiChuNo || '')}">Bảo lưu nợ ${money(o.noConLai)}</span>` : '<span class="badge ok">Không còn nợ</span>'}
            ${o.daAnDanh ? '<span class="badge muted">Đã ẩn danh</span>' : ''}
            <small>Kết thúc ${o.soCuTruKetThuc} cư trú · ${o.soXeKetThuc} xe${o.soYeuCauXeHuy ? ' · từ chối ' + o.soYeuCauXeHuy + ' yêu cầu xe' : ''}${o.taiKhoanDaXoa ? ' · xóa TK ' + esc(o.taiKhoanDaXoa) : ''} · bởi ${esc(o.nguoiThucHien || '—')}</small>
            <small>${o.daAnDanh ? 'Ẩn danh ' + dateTime(o.ngayAnDanh) + ' — ' + label(o.lyDoAnDanh) : 'Lưu trữ chứng từ đến ' + date(o.hanLuuTru) + (o.daHetHanLuuTru ? ' (đã hết hạn)' : '')}</small></div>
          ${o.daAnDanh ? '' : `<button class="btn ghost sm" data-ex="anonymise" data-id="${o.id}" title="Ẩn CCCD, số điện thoại, họ tên của cư dân đã chuyển đi">${icon('shield', 14)} Ẩn danh dữ liệu</button>`}</li>`).join('')}</ul></details>` : ''}</section>`;

    el.hidden = false;
    el.setAttribute('aria-label', 'Chi tiết căn ' + c.soCan);
    el.innerHTML = `<div class="dr-head"><div><h3>Căn ${esc(c.soCan)}</h3>
        <small>Tầng ${c.tang} · ${num(c.dienTich)} m² · ${label(c.loaiCan)}</small></div>
        ${badge(c.trangThai)}<button class="icon-btn" data-ex="close" aria-label="Đóng chi tiết">${icon('x', 18)}</button></div>
      <div class="dr-body">${mode === 'vehicles' ? vehSec + membersSec : membersSec + vehSec}${accountSec}${moveSec}</div>`;
    if (focus) el.querySelector('[data-ex=close]').focus();
  }

  // ---------- Ngăn chi tiết của màn Căn hộ: thông tin + sửa tại chỗ + tóm tắt cư dân/xe/công nợ ----------
  function renderAptDrawer(el, c, focus) {
    const members = membersOf(c);
    const veh = vehiclesOf(c);
    const debt = debtOf(c);
    const acc = idx.account.get(c.id);
    const xm = veh.filter((v) => v.loaiXe === 'XE_MAY').length;
    const info = st.editing
      ? `<form class="form-grid dr-form" data-apt-form="${c.id}" novalidate>${aptFields(c).map(fieldHtml).join('')}
          <div class="form-actions full"><button type="button" class="btn ghost" data-ex="cancelEdit">Hủy</button>
          <button type="submit" class="btn primary">Lưu thay đổi</button></div>
          <div class="form-error full" hidden></div></form>`
      : `<dl class="kv"><dt>Số căn</dt><dd><strong>${esc(c.soCan)}</strong></dd><dt>Tầng</dt><dd>${c.tang}</dd>
          <dt>Loại căn</dt><dd>${label(c.loaiCan)}</dd><dt>Diện tích</dt><dd>${num(c.dienTich)} m²</dd>
          <dt>Trạng thái</dt><dd>${badge(c.trangThai)}</dd><dt>Ghi chú</dt><dd>${esc(c.ghiChu || '—')}</dd>
          <dt>Tài khoản</dt><dd>${acc ? `${esc(acc.tenDangNhap)} ${acc.kichHoat ? '<span class="badge ok">Hoạt động</span>' : '<span class="badge bad">Khóa</span>'}` : '<span class="hint">Chưa cấp</span>'}</dd></dl>`;
    const infoSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('building', 15)} Thông tin căn hộ</h4>
        ${st.editing ? '' : `<button class="btn ghost sm" data-ex="editApt">${icon('pencil', 14)} Sửa</button>`}</div>${info}</section>`;
    const shownMembers = members.slice(0, 5);
    const peopleSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('users', 15)} Cư dân <span class="count">${members.length}</span></h4>
        <button class="btn ghost sm" data-ex="goPeople">Quản lý ›</button></div>
      ${members.length ? `<ul class="dr-list">${shownMembers.map((m) => `<li><span class="avatar ${m.laChuHo ? 'head' : ''}">${esc(initials(m.hoTen))}</span>
          <div class="grow"><strong>${esc(m.hoTen)}</strong>${m.laChuHo ? ' <span class="badge ok">Chủ hộ</span>' : ''}
          <small>${label(m.quanHeChuHo)} · ${label(m.loaiCuTru)}</small></div></li>`).join('')}</ul>${members.length > shownMembers.length ? `<p class="hint">…và ${members.length - shownMembers.length} người khác</p>` : ''}`
        : '<div class="dr-empty">Chưa có cư dân đang cư trú</div>'}</section>`;
    const vehSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('bike', 15)} Phương tiện <span class="count">${veh.length}</span></h4>
        <button class="btn ghost sm" data-ex="goVehicles">Quản lý ›</button></div>
      ${veh.length ? `<p>${xm} xe máy · ${veh.length - xm} ô tô</p>` : '<div class="dr-empty">Chưa đăng ký phương tiện</div>'}</section>`;
    const debtSec = data.invoices ? `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('card', 15)} Công nợ</h4>
        <button class="btn ghost sm" data-ex="goInvoices">Hóa đơn ›</button></div>
      ${debt ? `<p><strong class="neg">${money(debt.total)}</strong> còn nợ · ${debt.list.length} hóa đơn</p>
        <ul class="dr-list">${debt.list.slice(0, 3).map((h) => `<li><div class="grow"><code>${esc(h.maHoaDon)}</code><small>${esc(h.dotThu)} · hạn ${date(h.hanNop)}</small></div>
          <div class="num-col"><strong>${money(h.conNo)}</strong>${badge(h.trangThai)}</div></li>`).join('')}</ul>`
        : '<p class="ok-text">Không còn nợ</p>'}</section>` : '';
    const dangerSec = `<section class="dr-sec dr-danger"><div class="dr-sec-h"><h4>${icon('trash', 15)} Xóa căn hộ</h4></div>
      <p class="hint">Không xóa được căn đang có cư dân — hãy dùng “Chuyển đi” ở màn Cư dân &amp; Cư trú trước.</p>
      <div class="dr-actions"><button class="btn danger sm" data-ex="delApt" data-apt="${c.id}">${icon('trash', 14)} Xóa căn hộ…</button></div></section>`;
    el.hidden = false;
    el.setAttribute('aria-label', 'Chi tiết căn ' + c.soCan);
    el.innerHTML = `<div class="dr-head"><div><h3>Căn ${esc(c.soCan)}</h3>
        <small>Tầng ${c.tang} · ${num(c.dienTich)} m² · ${label(c.loaiCan)}</small></div>
        ${badge(c.trangThai)}<button class="icon-btn" data-ex="close" aria-label="Đóng chi tiết">${icon('x', 18)}</button></div>
      <div class="dr-body">${infoSec}${peopleSec}${vehSec}${debtSec}${dangerSec}</div>`;
    if (focus) el.querySelector('[data-ex=close]').focus();
  }

  // Ghi căn đang mở vào URL (#people?canHoId=…) để tải lại / chia sẻ liên kết; replaceState không kích hoạt hashchange.
  function syncUrl(id) {
    const [path, query = ''] = (location.hash || '').split('?');
    if (!path) return;
    const p = new URLSearchParams(query);
    if (id) p.set('canHoId', id); else p.delete('canHoId');
    const q = p.toString();
    history.replaceState(null, '', location.pathname + location.search + path + (q ? '?' + q : ''));
  }

  function select(id, focus = true) {
    st.sel = id;
    st.editing = false;
    syncUrl(id);
    renderGrid();
    renderDrawer(focus);
  }
  function closeDrawer() {
    const was = st.sel;
    st.sel = null;
    st.editing = false;
    syncUrl(null);
    renderGrid();
    renderDrawer();
    const card = was && root.querySelector(`.apt-card[data-apt="${was}"]`);
    if (card) card.focus();
  }

  async function refresh() {
    data = await loadData();
    index();
    if (st.sel && !idx.apt.get(st.sel)) { st.sel = null; st.editing = false; syncUrl(null); }
    renderAll();
  }
  function renderAll() {
    renderSeg();
    renderChips();
    renderGrid();
    renderDrawer();
  }

  // ---------- Sự kiện / events ----------
  root.addEventListener('click', async (e) => {
    const chip = e.target.closest('[data-floor]');
    if (chip) {
      st.tang = Number(chip.dataset.floor);
      st.q = '';
      $q('#exQ').value = '';
      return renderAll();
    }
    const seg = e.target.closest('[data-status]');
    if (seg) { st.status = seg.dataset.status; renderSeg(); return renderGrid(); }
    const card = e.target.closest('[data-apt].apt-card');
    if (card) { const id = Number(card.dataset.apt); return st.sel === id ? closeDrawer() : select(id); }
    const b = e.target.closest('[data-ex]');
    if (!b) return;
    if (b.dataset.ex === 'close') return closeDrawer();
    if (b.dataset.ex === 'editApt') { st.editing = true; renderDrawer(); const f = $q('#exDrawer input'); if (f) f.focus(); return; }
    if (b.dataset.ex === 'cancelEdit') { st.editing = false; return renderDrawer(); }
    const selApt = st.sel && idx.apt.get(st.sel);
    if (b.dataset.ex === 'goPeople' && selApt) { location.hash = `#people?canHoId=${selApt.id}`; return; }
    if (b.dataset.ex === 'goVehicles' && selApt) { location.hash = `#vehicles?canHoId=${selApt.id}`; return; }
    if (b.dataset.ex === 'goInvoices' && selApt) { location.hash = `#invoices?q=${encodeURIComponent(selApt.soCan)}`; return; }
    const canHoId = Number(b.dataset.apt || st.sel);
    const apt = idx.apt.get(canHoId);
    const payload = {
      canHoId,
      id: b.dataset.id ? Number(b.dataset.id) : null,
      apt,
      members: apt ? membersOf(apt) : [],
      row: b.dataset.ex === 'editVehicle' ? data.vehicles.find((r) => String(r.id) === b.dataset.id)
        : /Req$|reqFile/.test(b.dataset.ex) ? (data.requests || []).find((r) => String(r.id) === b.dataset.id)
          : b.dataset.ex === 'anonymise' ? (data.moveOuts || []).find((r) => String(r.id) === b.dataset.id) : undefined,
    };
    b.disabled = true;
    try {
      if (await onAction(b.dataset.ex, payload)) await refresh();
    } catch (err) {
      toast(err.message, 'bad');
    } finally {
      b.disabled = false;
    }
  });
  root.addEventListener('submit', async (e) => {
    const form = e.target.closest('form[data-apt-form]');
    if (!form) return;
    e.preventDefault();
    const id = Number(form.dataset.aptForm);
    const apt = idx.apt.get(id);
    const values = {};
    for (const f of aptFields(apt)) {
      if (f.type === 'html') continue;
      let v = form.elements[f.name].value.trim();
      if (v === '') v = null;
      if (v !== null && f.type === 'number') v = Number(v);
      values[f.name] = v;
    }
    const btn = form.querySelector('[type=submit]');
    btn.disabled = true;
    clearFieldErrors(form);
    try {
      if (await onAction('saveApt', { canHoId: id, id, apt, values })) {
        st.editing = false;
        await refresh();
        const a = idx.apt.get(id);
        if (a && !st.q.trim() && a.tang !== st.tang) { st.tang = a.tang; renderAll(); }
      }
    } catch (err) {
      const box = form.querySelector('.form-error');
      box.hidden = false;
      box.textContent = showFieldErrors(form, err) ? 'Vui lòng kiểm tra lại các ô được đánh dấu.' : err.message;
      btn.disabled = false;
    }
  });
  const loai = $q('#exLoai');
  if (loai) loai.addEventListener('change', () => { st.loai = loai.value; renderSeg(); renderGrid(); });
  $q('#exQ').addEventListener('input', (e) => {
    st.q = e.target.value;
    renderSeg();
    renderChips();
    renderGrid();
  });
  const veh = $q('#exVeh');
  if (veh) veh.addEventListener('change', () => { st.onlyVehicles = veh.checked; renderGrid(); });
  const onKey = (e) => {
    if (!root.isConnected) return document.removeEventListener('keydown', onKey);
    if (e.key === 'Escape' && st.sel && !document.querySelector('.modal-overlay')) closeDrawer();
  };
  document.addEventListener('keydown', onKey);

  renderAll();
  if (st.sel) renderDrawer();
  return { refresh };
}