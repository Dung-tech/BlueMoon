package com.bluemoon.web.admin;

import com.bluemoon.domain.PhanAnh;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.BillingService;
import com.bluemoon.service.CommunicationService;
import com.bluemoon.service.ExcelExportService;
import com.bluemoon.service.StatsService;
import com.bluemoon.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Phương tiện, thông báo, phản ánh, thống kê, xuất Excel (ADMIN) / Vehicles, comms, stats, export. */
@Tag(name = "Admin - Vận hành")
@RestController
@RequestMapping("/api/admin")
public class OperationsAdminController {
    public static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final VehicleService vehicleService;
    private final CommunicationService commService;
    private final StatsService statsService;
    private final BillingService billingService;
    private final ExcelExportService excel;

    public OperationsAdminController(VehicleService vehicleService, CommunicationService commService,
                                     StatsService statsService, BillingService billingService,
                                     ExcelExportService excel) {
        this.vehicleService = vehicleService;
        this.commService = commService;
        this.statsService = statsService;
        this.billingService = billingService;
        this.excel = excel;
    }

    // --- Phương tiện / Vehicles ---
    @GetMapping("/vehicles")
    public List<DangKyXeRes> vehicles(@RequestParam(required = false) Long canHoId,
                                      @RequestParam(defaultValue = "true") boolean active) {
        return vehicleService.search(canHoId, active);
    }

    @PostMapping("/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    public DangKyXeRes createVehicle(@Valid @RequestBody DangKyXeRequest req) {
        return vehicleService.create(req);
    }

    @PutMapping("/vehicles/{id}")
    public DangKyXeRes updateVehicle(@PathVariable Long id, @Valid @RequestBody DangKyXeRequest req) {
        return vehicleService.update(id, req);
    }

    @PostMapping("/vehicles/{id}/end")
    public DangKyXeRes endVehicle(@PathVariable Long id, @RequestBody(required = false) EndRequest req) {
        return vehicleService.end(id, req == null ? null : req.denNgay());
    }

    // --- Thông báo / Notifications ---
    @GetMapping("/notifications")
    public List<ThongBaoRes> notifications() {
        return commService.listNotifications();
    }

    @PostMapping("/notifications")
    @ResponseStatus(HttpStatus.CREATED)
    public ThongBaoRes createNotification(@Valid @RequestBody ThongBaoRequest req) {
        return commService.createNotification(req, CurrentUser.get().id());
    }

    @DeleteMapping("/notifications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteNotification(@PathVariable Long id) {
        commService.deleteNotification(id);
    }

    // --- Phản ánh / Feedback ---
    @GetMapping("/feedback")
    public List<PhanAnhRes> feedback(@RequestParam(required = false) PhanAnh.TrangThai trangThai) {
        return commService.listFeedback(trangThai);
    }

    @PutMapping("/feedback/{id}")
    public PhanAnhRes updateFeedback(@PathVariable Long id, @Valid @RequestBody PhanAnhUpdateRequest req) {
        return commService.updateFeedback(id, req);
    }

    // --- Thống kê / Stats ---
    @Operation(summary = "Thống kê tổng quan / Dashboard overview")
    @GetMapping("/stats/overview")
    public Overview overview() {
        return statsService.overview();
    }

    // --- Xuất Excel / Excel export ---
    @Operation(summary = "Xuất danh sách hóa đơn ra .xlsx / Export invoices")
    @GetMapping("/export/invoices")
    public ResponseEntity<byte[]> exportInvoices(@RequestParam(required = false) Long dotThuId) {
        return xlsx(excel.invoices(billingService.listInvoices(dotThuId, null, null)), "hoa-don.xlsx");
    }

    @Operation(summary = "Xuất lịch sử thanh toán ra .xlsx / Export payments")
    @GetMapping("/export/payments")
    public ResponseEntity<byte[]> exportPayments() {
        return xlsx(excel.payments(billingService.listPayments(null, null)), "thanh-toan.xlsx");
    }

    private ResponseEntity<byte[]> xlsx(byte[] data, String filename) {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentLength(data.length)
                .body(data);
    }
}
