// explorer.js — Bộ duyệt căn hộ dùng chung: chọn tầng → lưới thẻ căn hộ → ngăn chi tiết bên phải.
// Shared apartment explorer: floor selector → grid of apartment cards → right-hand detail drawer.
// Mẫu thiết kế tham khảo / design references: unit-availability floor maps (REMS, Nana UI Unit Map, PG Master),
// master–detail drawer pattern (PatternFly, UL Design System): xem docs/05-UX-Research.md.
import { esc, date, dateTime, label, badge, num, toast } from './ui.js';
import { icon } from './icons.js';

const norm = (s) => String(s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase();
const natural = (a, b) => String(a).localeCompare(String(b), 'vi', { numeric: true });
const initials = (name) => String(name || '?').trim().split(/\s+/).slice(-2).map((w) => w[0]).join('').toUpperCase();
const STATUS = [['ALL', 'Tất cả'], ['DANG_O', 'Đang ở'], ['CHO_THUE', 'Cho thuê'], ['TRONG', 'Trống']];
const MAX_SEARCH_RESULTS = 60;

/**
 * mode: 'people' | 'vehicles'
 * loadData(): Promise<{apts, residencies, vehicles, accounts}>
 * onAction(action, payload): Promise<boolean> — trả true nếu dữ liệu đã đổi (explorer tự tải lại).
 */
export async function mountExplorer(root, { mode, params = {}, loadData, onAction }) {
  let data = await loadData();
  let idx;
  const st = { tang: Number(params.tang) || null, q: params.q || '', status: 'ALL', onlyVehicles: false, sel: params.canHoId ? Number(params.canHoId) : null };

  function index() {
    const by = (rows, key) => rows.reduce((m, r) => (m.get(r[key]) ? m.get(r[key]).push(r) : m.set(r[key], [r]), m), new Map());
    idx = {
      members: by(data.residencies, 'canHoId'),
      vehicles: by(data.vehicles, 'canHoId'),
      account: new Map(data.accounts.filter((a) => a.canHoId).map((a) => [a.canHoId, a])),
      apt: new Map(data.apts.map((c) => [c.id, c])),
      floors: new Map(),
    };
    for (const c of data.apts) {
      if (!idx.floors.has(c.tang)) idx.floors.set(c.tang, []);
      idx.floors.get(c.tang).push(c);
    }
    idx.floors.forEach((list) => list.sort((a, b) => natural(a.soCan, b.soCan)));
  }
  const membersOf = (c) => idx.members.get(c.id) || [];
  const vehiclesOf = (c) => idx.vehicles.get(c.id) || [];
  const headOf = (c) => membersOf(c).find((m) => m.laChuHo);

  index();
  if (st.sel && idx.apt.get(st.sel)) st.tang = idx.apt.get(st.sel).tang;
  if (!st.tang) {
    st.tang = [...idx.floors.keys()].sort((a, b) => a - b).find((t) => idx.floors.get(t).some((c) => membersOf(c).length)) || 1;
  }

  root.innerHTML = `<div class="explorer mode-${mode}">
    <div class="ex-main">
      <div class="ex-tools">
        <label class="search"><span class="search-ic">${icon('search', 16)}</span>
          <input id="exQ" type="search" autocomplete="off" placeholder="Tìm số căn, chủ hộ, thành viên${mode === 'vehicles' ? ', biển số' : ''}…" value="${esc(st.q)}"></label>
        <div class="seg" id="exSeg" role="group" aria-label="Lọc theo trạng thái"></div>
        ${mode === 'vehicles' ? '<label class="check"><input type="checkbox" id="exVeh"> Chỉ căn có xe</label>' : ''}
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
    return list;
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
      ${acc ? `<span class="m acc" title="Đã có tài khoản đăng nhập">${icon('key', 13)}</span>` : ''}`;
    return `<button type="button" class="apt-card st-${c.trangThai} ${vacant ? 'is-vacant' : ''} ${st.sel === c.id ? 'sel' : ''}" data-apt="${c.id}" aria-pressed="${st.sel === c.id}">
      <span class="apt-top"><strong>${esc(c.soCan)}</strong><span class="pill st-${c.trangThai}">${label(c.trangThai)}</span></span>
      <span class="apt-sub">${showFloor ? 'Tầng ' + c.tang + ' · ' : ''}${num(c.dienTich)} m² · ${label(c.loaiCan)}</span>
      ${who}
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

    const vehSec = `<section class="dr-sec"><div class="dr-sec-h"><h4>${icon('bike', 15)} Phương tiện <span class="count">${veh.length}</span></h4>
        <button class="btn ghost sm" data-ex="addVehicle" data-apt="${c.id}">${icon('plus', 14)} Đăng ký xe</button></div>
      ${veh.length ? `<ul class="dr-list">${veh.map((v) => `<li>
          <span class="veh-ic ${v.loaiXe}">${icon(v.loaiXe === 'O_TO' ? 'car' : 'bike', 18)}</span>
          <div class="grow"><strong>${esc(v.bienSo)}</strong> <span class="badge">${label(v.loaiXe)}</span>
            <small>${[v.hangXe, v.mauXe, v.chuXe ? 'Chủ xe: ' + v.chuXe : null].filter(Boolean).map(esc).join(' · ') || '—'} · từ ${date(v.tuNgay)}</small></div>
          <button class="icon-btn sm" data-ex="editVehicle" data-id="${v.id}" title="Sửa" aria-label="Sửa xe ${esc(v.bienSo)}">${icon('pencil', 16)}</button>
          <button class="icon-btn sm danger" data-ex="endVehicle" data-id="${v.id}" title="Hủy đăng ký" aria-label="Hủy đăng ký xe ${esc(v.bienSo)}">${icon('trash', 16)}</button></li>`).join('')}</ul>`
        : '<div class="dr-empty">Chưa đăng ký phương tiện</div>'}</section>`;

    el.hidden = false;
    el.setAttribute('aria-label', 'Chi tiết căn ' + c.soCan);
    el.innerHTML = `<div class="dr-head"><div><h3>Căn ${esc(c.soCan)}</h3>
        <small>Tầng ${c.tang} · ${num(c.dienTich)} m² · ${label(c.loaiCan)}</small></div>
        ${badge(c.trangThai)}<button class="icon-btn" data-ex="close" aria-label="Đóng chi tiết">${icon('x', 18)}</button></div>
      <div class="dr-body">${mode === 'vehicles' ? vehSec + membersSec : membersSec + vehSec}${accountSec}</div>`;
    if (focus) el.querySelector('[data-ex=close]').focus();
  }

  function select(id, focus = true) {
    st.sel = id;
    renderGrid();
    renderDrawer(focus);
  }
  function closeDrawer() {
    const was = st.sel;
    st.sel = null;
    renderGrid();
    renderDrawer();
    const card = was && root.querySelector(`.apt-card[data-apt="${was}"]`);
    if (card) card.focus();
  }

  async function refresh() {
    data = await loadData();
    index();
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
    const canHoId = Number(b.dataset.apt || st.sel);
    const apt = idx.apt.get(canHoId);
    const payload = {
      canHoId,
      id: b.dataset.id ? Number(b.dataset.id) : null,
      apt,
      members: apt ? membersOf(apt) : [],
      row: b.dataset.ex === 'editVehicle' ? data.vehicles.find((r) => String(r.id) === b.dataset.id) : undefined,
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