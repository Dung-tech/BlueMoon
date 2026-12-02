// vehicle-requests.js — Hàng đợi duyệt yêu cầu xe của Ban quản trị: lọc theo trạng thái/loại, tìm kiếm, nhóm theo tầng, thẻ + "Hiện thêm".
// Admin approval queue for vehicle requests: status/type filters, search, grouped by floor, cards with "show more" (no long flat list).
import { esc, dateTime, label, badge } from './ui.js';
import { icon } from './icons.js';

const norm = (s) => String(s ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase();
const STATUS = [['CHO_DUYET', 'Chờ duyệt'], ['DA_DUYET', 'Đã duyệt'], ['TU_CHOI', 'Từ chối'], ['DA_HUY', 'Đã rút lại'], ['ALL', 'Tất cả']];
const PAGE = 12;

/**
 * load(): Promise<rows> — danh sách yêu cầu (YeuCauXeRes)
 * floorOf(canHoId): số tầng; act(action, row): Promise<boolean> — true nếu dữ liệu đổi (hàng đợi tự tải lại)
 */
export async function mountRequestQueue(root, { load, floorOf, act, initial = {} }) {
  let rows = await load();
  const st = { status: initial.status || (rows.some((r) => r.trangThai === 'CHO_DUYET') ? 'CHO_DUYET' : 'ALL'), loai: '', q: '', limit: PAGE };

  root.innerHTML = `<div class="rq">
    <div class="ex-tools">
      <label class="search"><span class="search-ic">${icon('search', 16)}</span>
        <input id="rqQ" type="search" autocomplete="off" placeholder="Tìm số căn, biển số, người gửi…"></label>
      <div class="seg" id="rqSeg" role="group" aria-label="Lọc theo trạng thái"></div>
      <select id="rqLoai" aria-label="Loại yêu cầu"><option value="">Mọi loại yêu cầu</option>
        ${['DANG_KY_MOI', 'GIA_HAN', 'HUY'].map((k) => `<option value="${k}">${esc(label(k))}</option>`).join('')}</select>
    </div>
    <div class="ex-summary" id="rqSummary"></div>
    <div id="rqList"></div></div>`;
  const $q = (s) => root.querySelector(s);

  const matches = (r) => {
    if (st.loai && r.loaiYeuCau !== st.loai) return false;
    const kw = norm($q('#rqQ').value.trim());
    return !kw || norm([r.soCan, r.bienSo, r.nguoiGui, r.chuXe, r.hangXe, r.ghiChu].join(' ')).includes(kw);
  };

  function renderSeg() {
    const base = rows.filter(matches);
    $q('#rqSeg').innerHTML = STATUS.map(([k, text]) => {
      const n = k === 'ALL' ? base.length : base.filter((r) => r.trangThai === k).length;
      return `<button type="button" class="${st.status === k ? 'on' : ''}" data-status="${k}">${text}<small>${n}</small></button>`;
    }).join('');
  }

  const cardHtml = (r) => {
    const pending = r.trangThai === 'CHO_DUYET';
    return `<article class="rq-card st-${r.trangThai}">
      <header><strong class="rq-apt">Căn ${esc(r.soCan)}</strong> ${badge(r.loaiYeuCau)} ${badge(r.trangThai)}</header>
      <div class="rq-plate"><span class="veh-ic ${r.loaiXe || ''}">${icon(r.loaiXe === 'O_TO' ? 'car' : 'bike', 18)}</span>
        <div><strong>${esc(r.bienSo || '—')}</strong><small>${[r.loaiXe ? label(r.loaiXe) : null, r.hangXe, r.mauXe].filter(Boolean).map(esc).join(' · ') || '&nbsp;'}</small></div></div>
      <dl class="rq-meta">
        <dt>Người gửi</dt><dd>${esc(r.nguoiGui || '—')}</dd>
        <dt>Gửi lúc</dt><dd>${dateTime(r.createdAt)}</dd>
        ${r.chuXe ? `<dt>Chủ xe</dt><dd>${esc(r.chuXe)}</dd>` : ''}
        ${r.ghiChu ? `<dt>Ghi chú</dt><dd>${esc(r.ghiChu)}</dd>` : ''}
        ${!pending && r.nguoiDuyet ? `<dt>Xử lý</dt><dd>${esc(r.nguoiDuyet)}${r.ngayDuyet ? ' · ' + dateTime(r.ngayDuyet) : ''}</dd>` : ''}
      </dl>
      ${r.lyDoTuChoi ? `<p class="rq-reason">${icon('info', 14)} Lý do từ chối: ${esc(r.lyDoTuChoi)}</p>` : ''}
      <footer>${r.coTep ? `<button class="btn ghost sm" data-rq="file" data-id="${r.id}" title="${esc(r.tenTep)}">${icon('file', 14)} Biểu mẫu</button>` : '<span class="muted">Không có tệp</span>'}
        <span class="spacer"></span>
        ${pending ? `<button class="btn danger sm" data-rq="reject" data-id="${r.id}">Từ chối</button><button class="btn primary sm" data-rq="approve" data-id="${r.id}">${icon('check', 14)} Duyệt</button>` : ''}</footer>
    </article>`;
  };

  function renderList() {
    const list = rows.filter(matches).filter((r) => st.status === 'ALL' || r.trangThai === st.status)
      .sort((a, b) => (floorOf(a.canHoId) - floorOf(b.canHoId)) || String(a.soCan).localeCompare(String(b.soCan), 'vi', { numeric: true })
        || (st.status === 'CHO_DUYET' ? String(a.createdAt).localeCompare(String(b.createdAt)) : String(b.createdAt).localeCompare(String(a.createdAt))));
    const shown = list.slice(0, st.limit);
    const byFloor = new Map();
    shown.forEach((r) => { const t = floorOf(r.canHoId); if (!byFloor.has(t)) byFloor.set(t, []); byFloor.get(t).push(r); });
    $q('#rqSummary').innerHTML = `<span><strong>${list.length}</strong> yêu cầu${st.status === 'CHO_DUYET' ? ' đang chờ duyệt' : ''}${list.length > shown.length ? ` · hiển thị ${shown.length}` : ''}</span>
      <span class="legend">Yêu cầu chỉ có hiệu lực (và chỉ tính phí) sau khi được duyệt</span>`;
    $q('#rqList').innerHTML = (shown.length ? [...byFloor.entries()].map(([t, items]) => `<section class="rq-floor">
        <h4>Tầng ${t || '—'} <span class="count">${items.length}</span></h4><div class="rq-grid">${items.map(cardHtml).join('')}</div></section>`).join('')
        : '<div class="empty">Không có yêu cầu phù hợp bộ lọc</div>')
      + (list.length > shown.length ? `<div class="rq-more"><button class="btn ghost" data-rq="more">Hiện thêm ${Math.min(PAGE, list.length - shown.length)} yêu cầu</button></div>` : '');
  }
  const renderAll = () => { renderSeg(); renderList(); };

  root.addEventListener('click', async (e) => {
    const seg = e.target.closest('[data-status]');
    if (seg) { st.status = seg.dataset.status; st.limit = PAGE; return renderAll(); }
    const b = e.target.closest('[data-rq]');
    if (!b) return;
    if (b.dataset.rq === 'more') { st.limit += PAGE; return renderList(); }
    const row = rows.find((r) => String(r.id) === b.dataset.id);
    b.disabled = true;
    try {
      if (await act(b.dataset.rq, row)) { rows = await load(); renderAll(); }
    } finally {
      b.disabled = false;
    }
  });
  $q('#rqQ').addEventListener('input', () => { st.limit = PAGE; renderAll(); });
  $q('#rqLoai').addEventListener('change', (e) => { st.loai = e.target.value; st.limit = PAGE; renderAll(); });
  renderAll();
}