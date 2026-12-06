package com.insure.app.web;

import com.insure.app.domain.ClaimStatus;
import com.insure.app.security.CurrentUser;
import com.insure.app.service.ClaimService;
import com.insure.app.web.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/claims")
@Tag(name = "Claims", description = "File, assign, approve or reject, and close claims")
public class ClaimController {

    private final ClaimService service;

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','AGENT')")
    @Operation(summary = "File a claim against an ACTIVE or EXPIRED policy")
    public ClaimResponse file(@Valid @RequestBody ClaimRequest request, @AuthenticationPrincipal CurrentUser user) {
        return service.file(request, user);
    }

    @GetMapping
    public PageResponse<ClaimResponse> search(@RequestParam(required = false) ClaimStatus status,
                                              @RequestParam(required = false) Long policyId,
                                              @RequestParam(required = false) Long adjusterId,
                                              @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(status, policyId, adjusterId, pageable);
    }

    @GetMapping("/{id}")
    public ClaimResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/events")
    @Operation(summary = "The claim's audit trail")
    public List<ClaimEventResponse> history(@PathVariable Long id) {
        return service.history(id);
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN','UNDERWRITER')")
    @Operation(summary = "Assign a claims adjuster; the claim moves to UNDER_REVIEW")
    public ClaimResponse assign(@PathVariable Long id, @Valid @RequestBody AssignAdjusterRequest request,
                                @AuthenticationPrincipal CurrentUser user) {
        return service.assign(id, request.adjusterId(), user);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','CLAIMS_ADJUSTER')")
    public ClaimResponse approve(@PathVariable Long id, @Valid @RequestBody(required = false) NotesRequest request,
                                 @AuthenticationPrincipal CurrentUser user) {
        return service.approve(id, request == null ? null : request.notes(), user);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','CLAIMS_ADJUSTER')")
    @Operation(summary = "Reject a claim under review; a reason is required")
    public ClaimResponse reject(@PathVariable Long id, @Valid @RequestBody NotesRequest request,
                                @AuthenticationPrincipal CurrentUser user) {
        return service.reject(id, request.notes(), user);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN','CLAIMS_ADJUSTER')")
    public ClaimResponse close(@PathVariable Long id, @Valid @RequestBody(required = false) NotesRequest request,
                               @AuthenticationPrincipal CurrentUser user) {
        return service.close(id, request == null ? null : request.notes(), user);
    }
}
