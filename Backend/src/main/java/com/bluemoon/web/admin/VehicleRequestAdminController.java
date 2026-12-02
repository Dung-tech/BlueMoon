package com.bluemoon.web.admin;

import com.bluemoon.domain.YeuCauXe;
import com.bluemoon.dto.Requests.QuyetDinhYeuCauXe;
import com.bluemoon.dto.Responses.YeuCauXeRes;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.VehicleRequestService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Hàng đợi duyệt yêu cầu xe (ADMIN) / vehicle request approval queue. */
@Tag(name = "Admin - Yêu cầu xe")
@RestController
@RequestMapping("/api/admin/vehicle-requests")
public class VehicleRequestAdminController {
    private final VehicleRequestService service;

    public VehicleRequestAdminController(VehicleRequestService service) {
        this.service = service;
    }

    @GetMapping
    public List<YeuCauXeRes> list(@RequestParam(required = false) YeuCauXe.TrangThai trangThai,
                                  @RequestParam(required = false) YeuCauXe.Loai loai,
                                  @RequestParam(required = false) Long canHoId) {
        return service.listAll(trangThai, loai, canHoId);
    }

    @PostMapping("/{id}/approve")
    public YeuCauXeRes approve(@PathVariable Long id) {
        return service.approve(id, CurrentUser.get());
    }

    @PostMapping("/{id}/reject")
    public YeuCauXeRes reject(@PathVariable Long id, @Valid @RequestBody QuyetDinhYeuCauXe req) {
        return service.reject(id, req.lyDo(), CurrentUser.get());
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable Long id) {
        return fileResponse(service.file(id, null));
    }

    public static ResponseEntity<byte[]> fileResponse(VehicleRequestService.FileData f) {
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType(f.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename*=UTF-8''" + URLEncoder.encode(f.name(), StandardCharsets.UTF_8))
                .header("X-Content-Type-Options", "nosniff")
                .body(f.data());
    }
}