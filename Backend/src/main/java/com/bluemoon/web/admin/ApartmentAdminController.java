package com.bluemoon.web.admin;

import com.bluemoon.domain.CanHo;
import com.bluemoon.dto.Requests.CanHoRequest;
import com.bluemoon.dto.Responses.CanHoDetail;
import com.bluemoon.dto.Responses.CanHoRes;
import com.bluemoon.service.ApartmentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Quản lý căn hộ (ADMIN) / Apartment management. */
@Tag(name = "Admin - Căn hộ")
@RestController
@RequestMapping("/api/admin/apartments")
public class ApartmentAdminController {
    private final ApartmentService service;

    public ApartmentAdminController(ApartmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<CanHoRes> list(@RequestParam(required = false) Integer tang,
                               @RequestParam(required = false) CanHo.LoaiCan loaiCan,
                               @RequestParam(required = false) CanHo.TrangThai trangThai,
                               @RequestParam(required = false) String q) {
        return service.search(tang, loaiCan, trangThai, q);
    }

    @GetMapping("/{id}")
    public CanHoDetail detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CanHoRes create(@Valid @RequestBody CanHoRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public CanHoRes update(@PathVariable Long id, @Valid @RequestBody CanHoRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
