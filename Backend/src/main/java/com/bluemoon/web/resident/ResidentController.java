package com.bluemoon.web.resident;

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

    public ResidentController(ResidentPortalService portal, BillingService billing, VehicleService vehicles,
                              CommunicationService comms) {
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
