package io.verigate.common.audit;

import java.time.LocalDateTime;

/** 조회용 감사 기록 한 줄. */
public record AuditEntry(long id, String tenantId, String actor, String action, String result, String target,
                         String requestId, String ip, LocalDateTime createdAt) {
}
