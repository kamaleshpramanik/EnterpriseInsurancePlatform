package com.insure.app.web;

import com.insure.app.domain.PolicyStatus;
import com.insure.app.service.PolicyService;
import com.insure.app.web.dto.PageResponse;
import com.insure.app.web.dto.PolicyRequest;
import com.insure.app.web.dto.PolicyResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/policies")
@Tag(name = "Policies", description = "Policy lifecycle: issue, activate, cancel, renew")
public class PolicyController {

    private final PolicyService service;

    public PolicyController(PolicyService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','AGENT')")
    @Operation(summary = "Issue a PENDING policy for a KYC-verified customer")
    public PolicyResponse create(@Valid @RequestBody PolicyRequest request) {
        return service.create(request);
    }

    @GetMapping
    public PageResponse<PolicyResponse> search(@RequestParam(required = false) PolicyStatus status,
                                               @RequestParam(required = false) Long customerId,
                                               @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(status, customerId, pageable);
    }

    @GetMapping("/{id}")
    public PolicyResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN','UNDERWRITER')")
    @Operation(summary = "Underwriter approves a PENDING policy")
    public PolicyResponse activate(@PathVariable Long id) {
        return service.activate(id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','UNDERWRITER')")
    public PolicyResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @PostMapping("/{id}/renew")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','AGENT')")
    @Operation(summary = "Issue the next term as a new PENDING policy")
    public PolicyResponse renew(@PathVariable Long id) {
        return service.renew(id);
    }
}
