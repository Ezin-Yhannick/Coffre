package com.example.mfa.audit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.mfa.common.GlobalExceptionHandler;
import com.example.mfa.qr.CallerIdentity;
import com.example.mfa.qr.CallerIdentityResolver;
import com.example.mfa.qr.UnauthenticatedCallerException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AdminAuditControllerTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private AuditService auditService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AdminAuditController controller = new AdminAuditController(callerIdentityResolver, auditService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listForwardsUserIdAndEventFiltersAndIncludesUserIdInEntries() throws Exception {
        UUID adminUserId = UUID.randomUUID();
        UUID adminDeviceId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        UUID targetDeviceId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(1, 50);

        AuditLog entry = new AuditLog(
                targetUserId,
                targetDeviceId,
                AuditEvent.DEVICE_REMOVED,
                "198.51.100.7",
                "deviceId=" + targetDeviceId);
        ReflectionTestUtils.setField(entry, "id", 99L);
        entry.setCreatedAt(Instant.parse("2026-11-29T12:30:00Z"));

        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenReturn(new CallerIdentity(adminUserId, adminDeviceId));
        when(auditService.listAll(eq(targetUserId), eq(AuditEvent.DEVICE_REMOVED), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entry), pageable, 51));

        mockMvc.perform(get("/api/admin/audit")
                .param("userId", targetUserId.toString())
                .param("event", "DEVICE_REMOVED")
                .param("page", "1")
                .param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(51))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(99))
                .andExpect(jsonPath("$.items[0].userId").value(targetUserId.toString()))
                .andExpect(jsonPath("$.items[0].event").value("DEVICE_REMOVED"))
                .andExpect(jsonPath("$.items[0].deviceId").value(targetDeviceId.toString()))
                .andExpect(jsonPath("$.items[0].ip").value("198.51.100.7"))
                .andExpect(jsonPath("$.items[0].details").value("deviceId=" + targetDeviceId))
                .andExpect(jsonPath("$.items[0].createdAt").exists());

        verify(callerIdentityResolver).resolveAccessToken(any());
        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verify(auditService).listAll(targetUserId, AuditEvent.DEVICE_REMOVED, pageable);
    }

    @Test
    void listWithoutFiltersUsesDefaultsAndNormalizesOutOfRangeParams() throws Exception {
        UUID adminUserId = UUID.randomUUID();
        UUID adminDeviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenReturn(new CallerIdentity(adminUserId, adminDeviceId));
        when(auditService.listAll(any(), any(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        mockMvc.perform(get("/api/admin/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));

        verify(auditService).listAll(null, null, PageRequest.of(0, 20));

        mockMvc.perform(get("/api/admin/audit")
                .param("page", "-3")
                .param("size", "250"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(100));

        verify(auditService).listAll(null, null, PageRequest.of(0, 100));
    }

    @Test
    void listWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(get("/api/admin/audit"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void listWhenUnauthenticatedReturnsJsonCode() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(get("/api/admin/audit"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
