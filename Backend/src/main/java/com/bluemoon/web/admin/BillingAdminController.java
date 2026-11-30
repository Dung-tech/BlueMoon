package com.bluemoon.web.admin;

import com.bluemoon.domain.HoaDon;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.BillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Khoản thu, đợt thu, hóa đơn, thanh toán, chỉ số tiện ích (ADMIN) / Billing management. */
@Tag(name = "Admin - Thu phí")
@RestController
@RequestMapping("/api/admin")
public class BillingAdminController {
    private final BillingService service;

    public BillingAdminController(BillingService service) {
        this.service = service;
    }

    // --- Khoản thu / Fees ---
    @GetMapping("/fees")
    public List<KhoanThuRes> fees() {
        return service.listFees();
    }

    @PostMapping("/fees")
    @ResponseStatus(HttpStatus.CREATED)
    public KhoanThuRes createFee(@Valid @RequestBody KhoanThuRequest req) {
        return service.createFee(req);
    }

    @PutMapping("/fees/{id}")
    public KhoanThuRes updateFee(@PathVariable Long id, @Valid @RequestBody KhoanThuRequest req) {
        return service.updateFee(id, req);
    }

    @DeleteMapping("/fees/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFee(@PathVariable Long id) {
        service.deleteFee(id);
    }

    // --- Đợt thu / Periods ---
    @GetMapping("/periods")
    public List<DotThuRes> periods() {
        return service.listPeriods();
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    public DotThuRes createPeriod(@Valid @RequestBody DotThuRequest req) {
        return service.createPeriod(req);
    }

    @PutMapping("/periods/{id}")
    public DotThuRes updatePeriod(@PathVariable Long id, @Valid @RequestBody DotThuRequest req) {
        return service.updatePeriod(id, req);
    }

    @DeleteMapping("/periods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePeriod(@PathVariable Long id) {
        service.deletePeriod(id);
    }

    // --- Hóa đơn / Invoices ---
    @GetMapping("/invoices")
    public List<HoaDonRes> invoices(@RequestParam(required = false) Long dotThuId,
                                    @RequestParam(required = false) HoaDon.TrangThai trangThai,
                                    @RequestParam(required = false) Long canHoId) {
        return service.listInvoices(dotThuId, trangThai, canHoId);
    }

    @GetMapping("/invoices/{id}")
    public HoaDonRes invoice(@PathVariable Long id) {
        return service.invoiceDetail(id);
    }

    @Operation(summary = "Lập hóa đơn hàng loạt cho một đợt / Batch-generate invoices for a period")
    @PostMapping("/invoices/generate")
    public GenerateResult generate(@Valid @RequestBody GenerateInvoicesRequest req) {
        return service.generateInvoices(req.dotThuId());
    }

    @DeleteMapping("/invoices/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInvoice(@PathVariable Long id) {
        service.deleteInvoice(id);
    }

    // --- Thanh toán / Payments ---
    @GetMapping("/payments")
    public List<ThanhToanRes> payments(@RequestParam(required = false) Long hoaDonId,
                                       @RequestParam(required = false) Long canHoId) {
        return service.listPayments(hoaDonId, canHoId);
    }

    @Operation(summary = "Ghi nhận thanh toán / Record a payment")
    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public ThanhToanRes pay(@Valid @RequestBody ThanhToanRequest req) {
        return service.recordPayment(req, CurrentUser.get().id());
    }

    // --- Chỉ số tiện ích / Utility readings ---
    @GetMapping("/utility-readings")
    public List<ChiSoRes> readings(@RequestParam(required = false) Long dotThuId,
                                   @RequestParam(required = false) Long canHoId) {
        return service.listReadings(dotThuId, canHoId);
    }

    @PostMapping("/utility-readings")
    @ResponseStatus(HttpStatus.CREATED)
    public ChiSoRes createReading(@Valid @RequestBody ChiSoRequest req) {
        return service.createReading(req);
    }

    @PutMapping("/utility-readings/{id}")
    public ChiSoRes updateReading(@PathVariable Long id, @Valid @RequestBody ChiSoRequest req) {
        return service.updateReading(id, req);
    }

    @DeleteMapping("/utility-readings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReading(@PathVariable Long id) {
        service.deleteReading(id);
    }
}
