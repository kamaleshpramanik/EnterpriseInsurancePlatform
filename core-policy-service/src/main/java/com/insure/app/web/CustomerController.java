package com.insure.app.web;

import com.insure.app.domain.KycStatus;
import com.insure.app.service.CustomerService;
import com.insure.app.web.dto.CustomerRequest;
import com.insure.app.web.dto.CustomerResponse;
import com.insure.app.web.dto.KycDecisionRequest;
import com.insure.app.web.dto.PageResponse;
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
@RequestMapping("/customers")
@Tag(name = "Customers", description = "Customer onboarding and KYC")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','AGENT')")
    @Operation(summary = "Register a customer (KYC starts as PENDING)")
    public CustomerResponse register(@Valid @RequestBody CustomerRequest request) {
        return service.register(request);
    }

    @GetMapping
    @Operation(summary = "Search customers by name or email, optionally by KYC status")
    public PageResponse<CustomerResponse> search(@RequestParam(required = false) String q,
                                                 @RequestParam(required = false) KycStatus kycStatus,
                                                 @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(q, kycStatus, pageable);
    }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping("/{id}/kyc")
    @PreAuthorize("hasAnyRole('ADMIN','UNDERWRITER')")
    @Operation(summary = "Record the KYC decision: VERIFIED or REJECTED")
    public CustomerResponse decideKyc(@PathVariable Long id, @Valid @RequestBody KycDecisionRequest request) {
        return service.decideKyc(id, request.status());
    }
}
