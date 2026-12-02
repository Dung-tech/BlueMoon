package com.bluemoon.service;

import com.bluemoon.domain.NoiQuy;
import com.bluemoon.dto.Requests.NoiQuyRequest;
import com.bluemoon.dto.Responses.NoiQuyRes;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.NoiQuyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Nội quy tòa nhà: Ban quản trị soạn, cư dân chỉ đọc / building rules: admin-edited, residents read-only. */
@Service
public class NoiQuyService {
    private final NoiQuyRepository repo;

    public NoiQuyService(NoiQuyRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<NoiQuyRes> listAll() {
        return repo.findAllByOrderByThuTuAscIdAsc().stream().map(NoiQuyRes::of).toList();
    }

    /** Chỉ các mục đang có hiệu lực, dành cho cư dân / active entries only, for residents. */
    @Transactional(readOnly = true)
    public List<NoiQuyRes> listActive() {
        return repo.findByHieuLucTrueOrderByThuTuAscIdAsc().stream().map(NoiQuyRes::of).toList();
    }

    @Transactional
    public NoiQuyRes create(NoiQuyRequest r) {
        NoiQuy n = new NoiQuy();
        apply(n, r);
        return NoiQuyRes.of(repo.save(n));
    }

    @Transactional
    public NoiQuyRes update(Long id, NoiQuyRequest r) {
        NoiQuy n = repo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy nội quy #" + id));
        apply(n, r);
        return NoiQuyRes.of(n);
    }

    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) {
            throw ApiException.notFound("Không tìm thấy nội quy #" + id);
        }
        repo.deleteById(id);
    }

    private void apply(NoiQuy n, NoiQuyRequest r) {
        n.setTieuDe(r.tieuDe().trim());
        n.setNoiDung(r.noiDung().trim());
        n.setThuTu(r.thuTu() == null ? 0 : r.thuTu());
        n.setHieuLuc(r.hieuLuc() == null || r.hieuLuc());
    }
}
