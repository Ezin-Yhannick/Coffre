package com.example.mfa.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuditControllerTest {

    @Mock
    private CallerIdentityResolver callerIdentityResolver;

    @Mock
    private AuditService auditService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuditController controller = new AuditController(callerIdentityResolver, auditService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listUsesDefaultPage0AndSize20() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        Pageable defaultPageable = PageRequest.of(0, 20);
        AuditLog entry = new AuditLog(userId, deviceId, AuditEvent.LOGIN_OK, "192.0.2.5", "ok");
        ReflectionTestUtils.setField(entry, "id", 42L);
        entry.setCreatedAt(Instant.parse("2026-11-29T12:00:00Z"));

        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(auditService.listForUser(eq(userId), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entry), defaultPageable, 1));

        mockMvc.perform(get("/api/me/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(42))
                .andExpect(jsonPath("$.items[0].event").value("LOGIN_OK"))
                .andExpect(jsonPath("$.items[0].deviceId").value(deviceId.toString()))
                .andExpect(jsonPath("$.items[0].ip").value("192.0.2.5"))
                .andExpect(jsonPath("$.items[0].details").value("ok"))
                .andExpect(jsonPath("$.items[0].createdAt").exists())
                .andExpect(jsonPath("$.items[0].userId").doesNotExist());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditService).listForUser(eq(userId), isNull(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
        verify(callerIdentityResolver, never()).resolveStepToken(any());
    }

    @Test
    void listClampsSizeAbove100To100AndBelow1To1() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(auditService.listForUser(eq(userId), isNull(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        mockMvc.perform(get("/api/me/audit").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));

        mockMvc.perform(get("/api/me/audit").param("size", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(1));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditService, org.mockito.Mockito.times(2))
                .listForUser(eq(userId), isNull(), pageableCaptor.capture());
        assertThat(pageableCaptor.getAllValues().get(0).getPageSize()).isEqualTo(100);
        assertThat(pageableCaptor.getAllValues().get(1).getPageSize()).isEqualTo(1);
    }

    @Test
    void listNormalizesNegativePageTo0() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(auditService.listForUser(eq(userId), isNull(), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        mockMvc.perform(get("/api/me/audit").param("page", "-5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0));

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(auditService).listForUser(eq(userId), isNull(), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
    }

    @Test
    void listForwardsEventFilterToService() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        when(callerIdentityResolver.resolveAccessToken(any())).thenReturn(new CallerIdentity(userId, deviceId));
        when(auditService.listForUser(eq(userId), eq(AuditEvent.QR_APPROVED), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(), inv.getArgument(2), 0));

        mockMvc.perform(get("/api/me/audit")
                .param("event", "QR_APPROVED")
                .param("page", "2")
                .param("size", "15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.size").value(15));

        verify(auditService).listForUser(userId, AuditEvent.QR_APPROVED, PageRequest.of(2, 15));
    }

    @Test
    void listWithInvalidEventReturns400() throws Exception {
        mockMvc.perform(get("/api/me/audit").param("event", "INVALID_EVENT"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(callerIdentityResolver, auditService);
    }

    @Test
    void listWhenUnauthenticatedReturns401() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(get("/api/me/audit"))
                .andExpect(status().isUnauthorized());

        verify(callerIdentityResolver, never()).resolveStepToken(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void listWhenUnauthenticatedReturnsJsonCode() throws Exception {
        when(callerIdentityResolver.resolveAccessToken(any()))
                .thenThrow(new UnauthenticatedCallerException("Missing token"));

        mockMvc.perform(get("/api/me/audit"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
