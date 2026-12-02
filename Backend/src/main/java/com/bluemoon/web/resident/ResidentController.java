package com.bluemoon.web.resident;

import com.bluemoon.dto.Requests.DongGopRequest;
import com.bluemoon.dto.Requests.PhanAnhRequest;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.security.AppUser;
import com.bluemoon.security.CurrentUser;
import com.bluemoon.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Cổng cư dân: chỉ xem dữ liệu của căn hộ mình / Resident portal: own apartment data only.
 */
@Tag(name = "Resident")
@RestController
@RequestMapping("/api/resident")
public class ResidentController {
    private final ResidentPortalService portal;
    private final BillingService billing;
    private final VehicleService vehicles;
    private final CommunicationService comms;
    private final NoiQuyService rules;

    public ResidentController(ResidentPortalService portal, BillingService billing, VehicleService vehicles,
                              CommunicationService comms, NoiQuyService rules) {
        this.rules = rules;
        this.portal = portal;
        this.billing = billing;
        this.vehicles = vehicles;
        this.comms = comms;
    }

    @GetMapping("/apartment")
    public CanHoDetail apartment() {
        return portal.myApartment(CurrentUser.get());
    }

    @GetMapping("/invoices")
    public List<HoaDonRes> invoices() {
        return billing.listInvoicesWithLines(portal.myCanHoId(CurrentUser.get()));
    }

    @GetMapping("/invoices/{id}")
    public HoaDonRes invoice(@PathVariable Long id) {
        HoaDonRes h = billing.invoiceDetail(id);
        if (!h.canHoId().equals(portal.myCanHoId(CurrentUser.get()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Hóa đơn không thuộc căn hộ của bạn");
        }
        return h;
    }

    @GetMapping("/funds")
    public List<QuyRes> funds() {
        return billing.openFunds(portal.myCanHoId(CurrentUser.get()));
    }

    @GetMapping("/funds/{dotThuId}/contributions")
    public List<ThanhToanRes> contributions(@PathVariable Long dotThuId) {
        return billing.contributions(dotThuId, portal.myCanHoId(CurrentUser.get()));
    }

    @PostMapping("/funds/{dotThuId}/contribute")
    @ResponseStatus(HttpStatus.CREATED)
    public DongGopKetQua contribute(@PathVariable Long dotThuId, @Valid @RequestBody DongGopRequest req) {
        AppUser u = CurrentUser.get();
        return billing.contribute(dotThuId, portal.myCanHoId(u), req, u.id());
    }

    @GetMapping("/rules")
    public List<NoiQuyRes> rules() {
        return rules.listActive();
    }

    @GetMapping("/payments")
    public List<ThanhToanRes> payments() {
        return billing.listPayments(null, portal.myCanHoId(CurrentUser.get()));
    }

    @GetMapping("/vehicles")
    public List<DangKyXeRes> vehicles() {
        return vehicles.search(portal.myCanHoId(CurrentUser.get()), true);
    }

    @GetMapping("/notifications")
    public List<ThongBaoRes> notifications() {
        return comms.notificationsFor(portal.myCanHoId(CurrentUser.get()));
    }

    @GetMapping("/feedback")
    public List<PhanAnhRes> myFeedback() {
        return comms.feedbackOf(CurrentUser.get().id());
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public PhanAnhRes submit(@Valid @RequestBody PhanAnhRequest req) {
        AppUser user = CurrentUser.get();
        return comms.submitFeedback(req, user.id(), portal.myCanHo(user));
    }
}
