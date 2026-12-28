package com.example.mfa.audit;

import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/audit")
public class AuditController {

    private final CallerIdentityResolver callerIdentityResolver;
    private final AuditService auditService;

    public AuditController(
            CallerIdentityResolver callerIdentityResolver,
            AuditService auditService) {
        this.callerIdentityResolver = Objects.requireNonNull(
                callerIdentityResolver, "callerIdentityResolver must not be null");
        this.auditService = Objects.requireNonNull(
                auditService, "auditService must not be null");
    }

    @GetMapping
    public AuditPageResponse<AuditEntryResponse> list(
            @RequestParam(required = false) AuditEvent event,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            HttpServletRequest request) {
        CallerIdentity caller = callerIdentityResolver.resolveAccessToken(request);
        Pageable pageable = AuditPagination.toPageable(page, size);
        Page<AuditLog> result = auditService.listForUser(caller.userId(), event, pageable);
        return AuditPageResponse.from(result, AuditEntryResponse::from);
    }
}
