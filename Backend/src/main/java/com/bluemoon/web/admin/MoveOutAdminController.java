package com.bluemoon.web.admin;

import com.bluemoon.dto.Requests.AnDanhRequest;
import com.bluemoon.dto.Requests.MoveOutRequest;
import com.bluemoon.dto.Responses.ChuyenDiRes;
import com.bluemoon.dto.Responses.MoveOutCheck;
import com.bluemoon.dto.Responses.NhatKyRes;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.AuditService;
import com.bluemoon.service.MoveOutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Chuyển đi, ẩn danh hóa dữ liệu cá nhân và nhật ký kiểm toán (ADMIN) / move-out, anonymisation and audit log. */
@Tag(name = "Admin - Chuyển đi & Nhật ký")
@RestController
@RequestMapping("/api/admin")
public class MoveOutAdminController {
    private final MoveOutService moveOut;
    private final AuditService audit;

    public MoveOutAdminController(MoveOutService moveOut, AuditService audit) {
        this.moveOut = moveOut;
        this.audit = audit;
    }

    @Operation(summary = "Danh sách kiểm tra trước khi chuyển đi / Move-out checklist")
    @GetMapping("/apartments/{id}/move-out-check")
    public MoveOutCheck check(@PathVariable Long id) {
        return moveOut.check(id);
    }

    @Operation(summary = "Thực hiện chuyển đi: kết thúc cư trú + xe, xóa tài khoản, căn về TRỐNG / Execute a move-out")
    @PostMapping("/apartments/{id}/move-out")
    @ResponseStatus(HttpStatus.CREATED)
    public ChuyenDiRes doMoveOut(@PathVariable Long id, @Valid @RequestBody MoveOutRequest req) {
        return moveOut.moveOut(id, req, CurrentUser.get());
    }

    @GetMapping("/move-outs")
    public List<ChuyenDiRes> moveOuts(@RequestParam(required = false) Long canHoId) {
        return moveOut.list(canHoId);
    }

    @Operation(summary = "Ẩn danh dữ liệu cá nhân của hộ đã chuyển đi (hết hạn lưu trữ hoặc theo NĐ 13/2023) / Anonymise")
    @PostMapping("/move-outs/{id}/anonymise")
    public ChuyenDiRes anonymise(@PathVariable Long id, @Valid @RequestBody AnDanhRequest req) {
        return moveOut.anonymise(id, req, CurrentUser.get());
    }

    @GetMapping("/audit-log")
    public List<NhatKyRes> auditLog(@RequestParam(required = false) Long canHoId,
                                    @RequestParam(defaultValue = "100") int limit) {
        return audit.list(canHoId, limit);
    }
}