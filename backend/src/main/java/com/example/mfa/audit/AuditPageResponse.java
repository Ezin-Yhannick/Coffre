package com.example.mfa.audit;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record AuditPageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static <T> AuditPageResponse<T> from(Page<AuditLog> page, Function<AuditLog, T> mapper) {
        List<T> items = page.getContent().stream().map(mapper).toList();
        return new AuditPageResponse<>(
                items,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
