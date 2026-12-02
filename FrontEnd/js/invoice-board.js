// invoice-board.js — Màn "Hóa đơn & Thanh toán": chọn đợt thu → KPI → lọc trạng thái (có số đếm) →
// danh sách có thanh tiến độ thu / bản đồ nợ theo tầng → ngăn chi tiết (khoản thu gom nhóm, lịch sử thanh toán, ghi nhận thu).
// Invoice board: period selector → KPI cards → status filter with counts → rows with paid-progress bar or a floor
// debt heat-map → detail drawer (grouped lines, payment history, record payment).
// Mẫu tham khảo / references: Stripe Invoices (status tiles + chips, detail page), Buildium Outstanding balances / lease ledger,
// AppFolio Delinquency, PatternFly Progress, KPI-card dashboards: xem docs/05-UX-Research.md (mục 4).
import { api, download, qs } from './api.js';
import { esc, money, num, date, dateTime, label, badge, toast, formModal, paged, FEE_GROUPS } from './ui.js';
import { icon } from './icons.js';

const STATUS = [['ALL', 'Tất cả'], ['CHUA_NOP', 'Chưa nộp'], ['NOP_MOT_PHAN', 'Một phần'], ['DA_NOP', 'Đã nộp']];
const SORTS = [['debt', 'Nợ nhiều nhất'], ['soCan', 'Số căn'], ['due', 'Hạn nộp sớm nhất']];
const norm = (s) => String(s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase();
const natural = (a, b) => String(a).localeCompare(String(b), 'vi', { numeric: true });
const sum = (list, k) => list.reduce((s, r) => s + Number(r[k] || 0), 0);
const pct = (a, b) => (b > 0 ? Math.round((a / b) * 1000) / 10 : 0);
const fmtPct = (v) => String(v).replace('.', ',') + '%';
const todayIso = () => new Date().toISOString().slice(0, 10);
const tone = (status) => ({ DA_NOP: 'ok', NOP_MOT_PHAN: 'warn', CHUA_NOP: 'bad' }[status] || '');

export async function mountInvoiceBoard(root, { params = {} } = {}) {
  const [periods, apts] = await Promise.all([api('/api/admin/periods'), api('/api/admin/apartments')]);
  const aptById = new Map(apts.map((c) => [c.id, c]));
  const sortedPeriods = [...periods].sort((a, b) => b.id - a.id);
  const monthly = sortedPeriods.find((d) => d.loai === 'HANG_THANG');
  const filtered = Boolean(params.trangThai || params.q);
  const st = {
    dot: params.dotThuId ? String(params.dotThuId) : (filtered || !monthly ? '' : String(monthly.id)),
    status: ['CHUA_NOP', 'NOP_MOT_PHAN', 'DA_NOP'].includes(params.trangThai) ? params.trangThai : 'ALL',
    onlyDebt: params.trangThai === 'CON_NO',
    q: params.q || '',
    sort: 'debt',
    view: 'list',
    sel: null,
  };
  let rows = [];

  root.innerHTML = `<div class="inv-board">
    <div class="toolbar ib-top">
      <label class="ib-period"><span>Đợt thu</span><select id="ibDot" aria-label="Chọn đợt thu">
        <option value="">Tất cả đợt thu</option>${sortedPeriods.map((d) => `<option value="${d.id}">${esc(d.ten)} (${esc(label(d.trangThai))})</option>`).join('')}</select></label>
      <span class="spacer"></span>
      <button class="btn ghost" data-ib="xlsx">⬇ Xuất Excel hóa đơn</button>
      <button class="btn primary" data-ib="generate">⚡ Lập hóa đơn hàng loạt</button>
    </div>
    <div class="stats kpi-strip" id="ibKpi"></div>
    <div class="explorer" id="ibEx">
      <div class="ex-main">
        <div class="ex-tools">
          <label class="search"><span class="search-ic">${icon('search', 16)}</span>
            <input id="ibQ" type="search" autocomplete="off" placeholder="Tìm số căn, mã hóa đơn…" value="${esc(st.q)}"></label>
          <div class="seg" id="ibSeg" role="group" aria-label="Lọc theo trạng thái"></div>
          <select id="ibSort" aria-label="Sắp xếp">${SORTS.map(([k, t]) => `<option value="${k}">${t}</option>`).join('')}</select>
          <div class="seg" id="ibView" role="group" aria-label="Kiểu hiển thị">
            <button type="button" data-view="list">${icon('receipt', 14)} Danh sách</button>
            <button type="button" data-view="map">${icon('dashboard', 14)} Bản đồ nợ</button></div>
        </div>
        <div class="ex-summary" id="ibSummary"></div>
        <div id="ibMain"></div>
      </div>
      <aside class="drawer" id="ibDrawer" role="complementary" hidden></aside>
    </div></div>`;
  const $q = (s) => root.querySelector(s);
  $q('#ibDot').value = st.dot;

  // ---------- Dữ liệu dẫn xuất / derived data ----------
  const periodName = () => (sortedPeriods.find((d) => String(d.id) === st.dot) || {}).ten;
  const overdue = (r) => r.trangThai !== 'DA_NOP' && r.hanNop && r.hanNop < todayIso();
  const matchQ = (r) => !st.q.trim() || norm(`${r.soCan} ${r.maHoaDon} ${r.dotThu}`).includes(norm(st.q.trim()));
  const baseRows = () => rows.filter(matchQ).filter((r) => !st.onlyDebt || r.trangThai !== 'DA_NOP');
  const visibleRows = () => baseRows().filter((r) => st.status === 'ALL' || r.trangThai === st.status).sort((a, b) => {
    if (st.sort === 'soCan') return natural(a.soCan, b.soCan) || natural(a.maHoaDon, b.maHoaDon);
    if (st.sort === 'due') return String(a.hanNop).localeCompare(String(b.hanNop)) || natural(a.soCan, b.soCan);
    return Number(b.conNo) - Number(a.conNo) || natural(a.soCan, b.soCan);
  });

  // ---------- KPI ----------
  function renderKpi() {
    const total = sum(rows, 'tongTien');
    const paid = sum(rows, 'daThanhToan');
    const rate = pct(paid, total);
    const debtApts = new Set(rows.filter((r) => Number(r.conNo) > 0).map((r) => r.canHoId));
    const scope = st.dot ? periodName() || 'đợt đã chọn' : 'tất cả các đợt';
    $q('#ibKpi').innerHTML = `
      <div class="stat"><span>Phải thu</span><strong>${money(total)}</strong><small>${num(rows.length)} hóa đơn · ${esc(scope)}</small></div>
      <div class="stat ok"><span>Đã thu</span><strong>${money(paid)}</strong><small>${num(rows.filter((r) => r.trangThai === 'DA_NOP').length)} hóa đơn đã nộp đủ</small></div>
      <div class="stat ${rate >= 80 ? 'ok' : rate >= 50 ? 'warn' : 'bad'}"><span>Tỉ lệ thu</span><strong>${fmtPct(rate)}</strong>
        <span class="progress ${rate >= 80 ? 'ok' : rate >= 50 ? 'warn' : 'bad'}" role="progressbar" aria-valuenow="${rate}" aria-valuemin="0" aria-valuemax="100"><i style="width:${Math.min(100, rate)}%"></i></span></div>
      <div class="stat bad"><span>Số căn còn nợ</span><strong>${num(debtApts.size)}</strong><small>Còn nợ ${money(total - paid)}</small></div>`;
  }

  // ---------- Thanh lọc / filters ----------
  function renderSeg() {
    const base = baseRows();
    $q('#ibSeg').innerHTML = STATUS.map(([k, text]) => {
      const n = k === 'ALL' ? base.length : base.filter((r) => r.trangThai === k).length;
      return `<button type="button" class="${st.status === k ? 'on' : ''}" data-status="${k}" aria-pressed="${st.status === k}">${text}<small>${n}</small></button>`;
    }).join('');
    $q('#ibView').querySelectorAll('[data-view]').forEach((b) => b.classList.toggle('on', b.dataset.view === st.view));
  }

  // ---------- Danh sách có thanh tiến độ / list rows with progress ----------
  function rowHtml(r) {
    const p = Math.min(100, pct(Number(r.daThanhToan), Number(r.tongTien)));
    const c = aptById.get(r.canHoId);
    const debt = Number(r.conNo) > 0;
    return `<div class="inv-row st-${r.trangThai} ${st.sel === r.id ? 'sel' : ''}" data-inv="${r.id}" tabindex="0" role="button" aria-label="Hóa đơn ${esc(r.maHoaDon)}, căn ${esc(r.soCan)}">
      <span class="ir-apt"><strong>${esc(r.soCan)}</strong><small>${c ? 'Tầng ' + c.tang : ''}${st.dot ? '' : (c ? ' · ' : '') + esc(r.dotThu)}</small></span>
      <span class="ir-prog"><span class="progress ${tone(r.trangThai)}" role="progressbar" aria-valuenow="${p}" aria-valuemin="0" aria-valuemax="100"><i style="width:${p}%"></i></span>
        <small>${fmtPct(p)} · ${money(r.daThanhToan)} / ${money(r.tongTien)}</small></span>
      <span class="ir-debt ${debt ? 'neg' : ''}">${money(r.conNo)}</span>
      <span class="ir-st">${badge(r.trangThai)}${overdue(r) ? '<span class="badge bad">Quá hạn</span>' : ''}</span>
      <span class="ir-due">${date(r.hanNop)}</span>
      <span class="ir-act">${r.trangThai !== 'DA_NOP' ? `<button type="button" class="btn primary sm" data-pay="${r.id}">Thu tiền</button>` : ''}</span></div>`;
  }
  function listHtml(list) {
    if (!list.length) return '<div class="empty">Không có hóa đơn phù hợp bộ lọc</div>';
    return paged(list, 30, (part) => `<div class="inv-list"><div class="inv-row head" aria-hidden="true"><span>Căn</span><span>Tiến độ thu</span><span class="r">Còn nợ</span><span>Trạng thái</span><span>Hạn nộp</span><span></span></div>${part.map(rowHtml).join('')}</div>`);
  }

  // ---------- Bản đồ nợ theo tầng / floor debt heat-map ----------
  function aggregate(invs) {
    if (!invs.length) return 'none';
    if (invs.every((r) => r.trangThai === 'DA_NOP')) return 'DA_NOP';
    return sum(invs, 'daThanhToan') > 0 ? 'NOP_MOT_PHAN' : 'CHUA_NOP';
  }
  function mapHtml() {
    const byApt = new Map();
    for (const r of rows) (byApt.get(r.canHoId) || byApt.set(r.canHoId, []).get(r.canHoId)).push(r);
    const matchIds = new Set(baseRows().map((r) => r.canHoId));
    const floors = new Map();
    for (const c of apts) (floors.get(c.tang) || floors.set(c.tang, []).get(c.tang)).push(c);
    const active = st.status !== 'ALL' || st.q.trim() || st.onlyDebt;
    const legend = `<div class="hm-legend"><span><i class="st-DA_NOP"></i>Đã nộp</span><span><i class="st-NOP_MOT_PHAN"></i>Nộp một phần</span><span><i class="st-CHUA_NOP"></i>Chưa nộp</span><span><i class="st-none"></i>Không có hóa đơn</span></div>`;
    const body = [...floors.keys()].sort((a, b) => b - a).map((t) => {
      const list = floors.get(t).sort((a, b) => natural(a.soCan, b.soCan));
      const withInv = list.filter((c) => byApt.has(c.id));
      const debt = sum(withInv.flatMap((c) => byApt.get(c.id)), 'conNo');
      const cells = list.map((c) => {
        const invs = byApt.get(c.id) || [];
        const agg = aggregate(invs);
        const dim = active && !(matchIds.has(c.id) && (st.status === 'ALL' || agg === st.status));
        const tip = invs.length ? `${c.soCan} · ${label(agg)} · còn nợ ${money(sum(invs, 'conNo'))}` : `${c.soCan} · không có hóa đơn trong phạm vi đã chọn`;
        return `<button type="button" class="hm-cell st-${agg} ${dim ? 'dim' : ''}" data-hm="${c.id}" title="${esc(tip)}" aria-label="${esc(tip)}">${esc(c.soCan)}</button>`;
      }).join('');
      return `<div class="hm-row"><span class="hm-floor">T${t}</span><div class="hm-cells">${cells}</div>
        <span class="hm-sum">${debt > 0 ? `Nợ <b>${money(debt)}</b>` : withInv.length ? '<span class="ok-text">Đủ</span>' : '—'}</span></div>`;
    }).join('');
    return `${legend}<div class="hm">${body}</div>`;
  }

  function renderMain() {
    const list = visibleRows();
    const base = baseRows();
    const debtChip = st.onlyDebt ? ` · <span class="chip-note">Chỉ hóa đơn còn nợ <button type="button" class="link-btn" data-ib="clearDebt">Bỏ lọc ✕</button></span>` : '';
    $q('#ibSummary').innerHTML = `<span><strong>${list.length}</strong>/${base.length} hóa đơn · Phải thu <b>${money(sum(list, 'tongTien'))}</b> · Đã thu <b>${money(sum(list, 'daThanhToan'))}</b> · Còn nợ <b class="neg">${money(sum(list, 'conNo'))}</b>${debtChip}</span>`;
    $q('#ibMain').innerHTML = st.view === 'map' ? mapHtml() : listHtml(list);
  }
  function renderAll() { renderKpi(); renderSeg(); renderMain(); }

  // ---------- Ngăn chi tiết / drawer ----------
  function linesHtml(lines = []) {
    if (!lines.length) return '<div class="dr-empty">Chưa có khoản nào</div>';
    const buckets = FEE_GROUPS.map((g) => ({ ...g, items: [] }));
    const other = { title: 'Khoản khác', loai: [], items: [] };
    for (const l of lines) (buckets.find((g) => g.loai.includes(l.loai)) || other).items.push(l);
    return [...buckets, other].filter((g) => g.items.length).map((g) => `<div class="fee-group"><header><h5>${esc(g.title)}</h5><b>${money(sum(g.items, 'thanhTien'))}</b></header>
      <ul class="dr-lines">${g.items.map((l) => `<li><span class="nm">${esc(l.khoanThu)}${l.moTa ? `<small>${esc(l.moTa)}</small>` : ''}</span>
        <span class="qty">${num(l.soLuong)} × ${num(l.donGia)}</span><b>${money(l.thanhTien)}</b></li>`).join('')}</ul></div>`).join('');
  }
  function renderDrawer(h, pays) {
    const el = $q('#ibDrawer');
    const r = rows.find((x) => x.id === h.id) || h;
    const c = aptById.get(h.canHoId);
    const p = Math.min(100, pct(Number(h.daThanhToan), Number(h.tongTien)));
    const others = rows.filter((x) => x.canHoId === h.canHoId && x.id !== h.id);
    el.hidden = false;
    $q('#ibEx').classList.add('has-drawer');
    el.setAttribute('aria-label', 'Chi tiết hóa đơn ' + h.maHoaDon);
    el.innerHTML = `<div class="dr-head"><div><h3>Căn ${esc(h.soCan)}</h3><small><code>${esc(h.maHoaDon)}</code> · ${c ? 'Tầng ' + c.tang + ' · ' : ''}${esc(h.dotThu)}</small></div>
        ${badge(h.trangThai)}<button class="icon-btn" data-ib="close" aria-label="Đóng chi tiết">${icon('x', 18)}</button></div>
      <div class="dr-body">
        <section class="dr-sec"><div class="pay-big"><span class="progress ${tone(h.trangThai)}"><i style="width:${p}%"></i></span><b>${fmtPct(p)}</b></div>
          <dl class="kv"><dt>Tổng tiền</dt><dd><strong>${money(h.tongTien)}</strong></dd><dt>Đã thu</dt><dd>${money(h.daThanhToan)}</dd>
            <dt>Còn nợ</dt><dd><strong class="${Number(h.conNo) > 0 ? 'neg' : 'ok-text'}">${money(h.conNo)}</strong></dd>
            <dt>Hạn nộp</dt><dd>${date(h.hanNop)}${overdue(r) ? ' <span class="badge bad">Quá hạn</span>' : ''}</dd></dl>
          <div class="dr-actions">${h.trangThai !== 'DA_NOP' ? `<button type="button" class="btn primary sm" data-pay="${h.id}">${icon('card', 14)} Ghi nhận thanh toán</button>` : ''}
            <button type="button" class="btn ghost sm" data-ib="apt" data-apt="${h.canHoId}">${icon('building', 14)} Xem căn hộ</button></div></section>
        <section class="dr-sec"><div class="dr-sec-h"><h4>${icon('receipt', 15)} Chi tiết khoản thu</h4></div>${linesHtml(h.chiTiet || [])}</section>
        <section class="dr-sec"><div class="dr-sec-h"><h4>${icon('history', 15)} Lịch sử thanh toán <span class="count">${pays.length}</span></h4></div>
          ${pays.length ? `<ul class="dr-list">${pays.map((x) => `<li><span class="veh-ic OK">${icon('check', 16)}</span>
            <div class="grow"><strong>${money(x.soTien)}</strong> <span class="badge">${esc(label(x.phuongThuc))}</span>
              <small>${dateTime(x.thoiDiem)}${x.maGiaoDich ? ' · mã ' + esc(x.maGiaoDich) : ''}${x.nguoiNop ? ' · ' + esc(x.nguoiNop) : ''} · ghi nhận bởi ${esc(x.nguoiGhiNhan || '—')}</small></div></li>`).join('')}</ul>`
            : '<div class="dr-empty">Chưa có thanh toán</div>'}</section>
        ${others.length ? `<section class="dr-sec"><div class="dr-sec-h"><h4>Hóa đơn khác của căn ${esc(h.soCan)} <span class="count">${others.length}</span></h4></div>
          <ul class="dr-list">${others.map((x) => `<li class="clickable" data-inv="${x.id}" tabindex="0" role="button"><div class="grow"><code>${esc(x.maHoaDon)}</code><small>${esc(x.dotThu)}</small></div>
            <div class="num-col"><strong>${money(x.conNo)}</strong>${badge(x.trangThai)}</div></li>`).join('')}</ul></section>` : ''}
      </div>`;
  }
  async function select(id) {
    st.sel = id;
    renderMain();
    const el = $q('#ibDrawer');
    el.hidden = false;
    $q('#ibEx').classList.add('has-drawer');
    if (!el.querySelector('.dr-head')) el.innerHTML = '<div class="dr-body"><div class="dr-empty">Đang tải…</div></div>';
    const [h, pays] = await Promise.all([api('/api/admin/invoices/' + id), api('/api/admin/payments' + qs({ hoaDonId: id }))]);
    if (st.sel !== id) return;
    renderDrawer(h, pays);
    const closeBtn = el.querySelector('[data-ib=close]');
    if (closeBtn && document.activeElement && document.activeElement.closest('.inv-row, .hm-cell')) closeBtn.focus();
  }
  function closeDrawer() {
    const was = st.sel;
    st.sel = null;
    const el = $q('#ibDrawer');
    el.hidden = true;
    el.innerHTML = '';
    $q('#ibEx').classList.remove('has-drawer');
    renderMain();
    const row = was && root.querySelector(`[data-inv="${was}"]`);
    if (row) row.focus();
  }

  // ---------- Tải lại / reload ----------
  async function load() {
    rows = await api('/api/admin/invoices' + qs(st.dot ? { dotThuId: st.dot } : {}));
    if (st.sel && !rows.some((r) => r.id === st.sel)) closeDrawer();
    renderAll();
  }
  async function reload() {
    await load();
    if (st.sel) await select(st.sel);
  }

  // ---------- Hành động / actions ----------
  async function pay(id) {
    const h = rows.find((x) => x.id === id);
    if (!h) return;
    const r = await formModal(`Thu tiền — ${h.maHoaDon}`, [
      { type: 'html', html: `<p>Căn <b>${esc(h.soCan)}</b> · Tổng ${money(h.tongTien)} · Đã thu ${money(h.daThanhToan)} · <b>Còn nợ ${money(h.conNo)}</b></p>` },
      { name: 'soTien', label: 'Số tiền thu (đ)', type: 'number', min: 1, step: '1', required: true, value: Number(h.conNo) },
      { name: 'phuongThuc', label: 'Phương thức', type: 'select', options: ['TIEN_MAT', 'CHUYEN_KHOAN', 'QR'], required: true, value: 'TIEN_MAT' },
      { name: 'nguoiNop', label: 'Người nộp' },
      { name: 'maGiaoDich', label: 'Mã giao dịch (nếu chuyển khoản)' },
      { name: 'ghiChu', label: 'Ghi chú', full: true },
    ], { submitText: 'Ghi nhận thanh toán', onSubmit: (v) => api('/api/admin/payments', { method: 'POST', body: { ...v, hoaDonId: id } }) });
    if (r) {
      toast(`Đã ghi nhận ${money(r.soTien)} — hóa đơn: ${label(r.trangThaiHoaDon)}`);
      await reload();
    }
  }
  async function generate() {
    const open = (await api('/api/admin/periods')).filter((d) => d.trangThai === 'MO' && d.loai === 'HANG_THANG').map((d) => [d.id, d.ten]);
    const r = await formModal('Lập hóa đơn hàng loạt', [
      { type: 'html', html: '<p class="hint">Hệ thống lập hóa đơn cho mọi căn đang sử dụng (không phải "Trống"): phí dịch vụ & quản lý theo m², phí gửi xe theo số xe đăng ký, điện/nước/internet theo chỉ số tiện ích của đợt. Căn đã có hóa đơn sẽ được bỏ qua.</p>' },
      { name: 'dotThuId', label: 'Đợt thu hàng tháng (đang mở)', type: 'select', options: open, required: true, full: true },
    ], { submitText: 'Lập hóa đơn', onSubmit: (v) => api('/api/admin/invoices/generate', { method: 'POST', body: { dotThuId: Number(v.dotThuId) } }) });
    if (r) {
      toast(`Đã lập ${r.soHoaDonTao} hóa đơn, bỏ qua ${r.soBoQua}. Tổng ${money(r.tongTien)}`);
      await reload();
    }
  }

  // ---------- Sự kiện / events ----------
  const guard = (fn) => async (...a) => { try { await fn(...a); } catch (err) { toast(err.message, 'bad'); } };
  root.addEventListener('click', guard(async (e) => {
    const payBtn = e.target.closest('[data-pay]');
    if (payBtn) { e.stopPropagation(); return pay(Number(payBtn.dataset.pay)); }
    const seg = e.target.closest('[data-status]');
    if (seg) { st.status = seg.dataset.status; renderSeg(); return renderMain(); }
    const view = e.target.closest('[data-view]');
    if (view) { st.view = view.dataset.view; renderSeg(); return renderMain(); }
    const ib = e.target.closest('[data-ib]');
    if (ib) {
      const act = ib.dataset.ib;
      if (act === 'xlsx') return download('/api/admin/export/invoices' + qs(st.dot ? { dotThuId: st.dot } : {}), 'hoa-don.xlsx');
      if (act === 'generate') return generate();
      if (act === 'close') return closeDrawer();
      if (act === 'clearDebt') { st.onlyDebt = false; renderSeg(); return renderMain(); }
      if (act === 'apt') { location.hash = `#apartments?canHoId=${ib.dataset.apt}`; return; }
    }
    const cell = e.target.closest('[data-hm]');
    if (cell) {
      const invs = rows.filter((r) => r.canHoId === Number(cell.dataset.hm)).sort((a, b) => Number(b.conNo) - Number(a.conNo));
      if (!invs.length) return toast('Căn này chưa có hóa đơn trong phạm vi đã chọn', 'bad');
      return st.sel === invs[0].id ? closeDrawer() : select(invs[0].id);
    }
    const row = e.target.closest('[data-inv]');
    if (row) { const id = Number(row.dataset.inv); return st.sel === id && row.classList.contains('inv-row') ? closeDrawer() : select(id); }
  }));
  root.addEventListener('keydown', (e) => {
    if (e.key !== 'Enter' && e.key !== ' ') return;
    const row = e.target.closest('.inv-row[data-inv], li[data-inv]');
    if (row && e.target === row) { e.preventDefault(); row.click(); }
  });
  $q('#ibDot').addEventListener('change', guard(async (e) => { st.dot = e.target.value; await load(); }));
  $q('#ibQ').addEventListener('input', (e) => { st.q = e.target.value; renderSeg(); renderMain(); });
  $q('#ibSort').addEventListener('change', (e) => { st.sort = e.target.value; renderMain(); });
  const onKey = (e) => {
    if (!root.isConnected) return document.removeEventListener('keydown', onKey);
    if (e.key === 'Escape' && st.sel && !document.querySelector('.modal-overlay')) closeDrawer();
  };
  document.addEventListener('keydown', onKey);

  await load();
  return { reload };
}