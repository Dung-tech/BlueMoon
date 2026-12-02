package com.bluemoon.web.admin;

import com.bluemoon.dto.Requests.NoiQuyRequest;
import com.bluemoon.dto.Responses.NoiQuyRes;
import com.bluemoon.service.NoiQuyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Soạn nội quy tòa nhà (chỉ ADMIN) / building rules authoring (ADMIN only). */
@Tag(name = "Admin - Nội quy")
@RestController
@RequestMapping("/api/admin/rules")
public class RulesAdminController {
    private final NoiQuyService service;

    public RulesAdminController(NoiQuyService service) {
        this.service = service;
    }

    @GetMapping
    public List<NoiQuyRes> list() {
        return service.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NoiQuyRes create(@Valid @RequestBody NoiQuyRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public NoiQuyRes update(@PathVariable Long id, @Valid @RequestBody NoiQuyRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
