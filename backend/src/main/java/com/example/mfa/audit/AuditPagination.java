package com.example.mfa.audit;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

final class AuditPagination {

    static final int MIN_SIZE = 1;
    static final int MAX_SIZE = 100;

    private AuditPagination() {
    }

    static Pageable toPageable(int page, int size) {
        int normalizedPage = Math.max(0, page);
        int normalizedSize = Math.clamp(size, MIN_SIZE, MAX_SIZE);
        return PageRequest.of(normalizedPage, normalizedSize);
    }
}
