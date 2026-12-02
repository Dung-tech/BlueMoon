package com.bluemoon.web.admin;

import com.bluemoon.domain.CuTru;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.service.PeopleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Quản lý cư dân, cư trú và tài khoản (ADMIN) / Residents, residency and accounts. */
@Tag(name = "Admin - Cư dân & Cư trú")
@RestController
@RequestMapping("/api/admin")
public class PeopleAdminController {
    private final PeopleService service;

    public PeopleAdminController(PeopleService service) {
        this.service = service;
    }

    @GetMapping("/residents")
    public List<CuDanRes> residents(@RequestParam(required = false) String q) {
        return service.searchResidents(q);
    }

    @GetMapping("/residents/{id}")
    public CuDanRes resident(@PathVariable Long id) {
        return service.residentDetail(id);
    }

    @PostMapping("/residents")
    @ResponseStatus(HttpStatus.CREATED)
    public CuDanRes createResident(@Valid @RequestBody CuDanRequest req) {
        return service.createResident(req);
    }

    @PutMapping("/residents/{id}")
    public CuDanRes updateResident(@PathVariable Long id, @Valid @RequestBody CuDanRequest req) {
        return service.updateResident(id, req);
    }

    @DeleteMapping("/residents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResident(@PathVariable Long id) {
        service.deleteResident(id);
    }

    @GetMapping("/residencies")
    public List<CuTruRes> residencies(@RequestParam(required = false) Long canHoId,
                                      @RequestParam(required = false) CuTru.LoaiCuTru loai,
                                      @RequestParam(defaultValue = "true") boolean active) {
        return service.searchResidency(canHoId, loai, active);
    }

    @PostMapping("/residencies")
    @ResponseStatus(HttpStatus.CREATED)
    public CuTruRes createResidency(@Valid @RequestBody CuTruRequest req) {
        return service.createResidency(req);
    }

    @PutMapping("/residencies/{id}")
    public CuTruRes updateResidency(@PathVariable Long id, @Valid @RequestBody CuTruRequest req) {
        return service.updateResidency(id, req);
    }

    @PostMapping("/residencies/{id}/end")
    public CuTruRes endResidency(@PathVariable Long id, @RequestBody(required = false) EndRequest req) {
        return service.endResidency(id, req == null ? null : req.denNgay());
    }

    @GetMapping("/accounts")
    public List<TaiKhoanRes> accounts() {
        return service.listAccounts();
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    public CapTaiKhoanKetQua createAccount(@Valid @RequestBody CapTaiKhoanRequest req) {
        return service.createResidentAccount(req);
    }

    @PostMapping("/accounts/{id}/reset-password")
    public CapTaiKhoanKetQua resetPassword(@PathVariable Long id) {
        return service.resetAccountPassword(id);
    }
}
