package io.verigate.common.audit;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 추가 전용(append-only) 감사 기록 (API 키 발급/로테이션/폐기, 가입 ...).
 *
 * <p>요청 중에 호출되면 requestId(로그 MDC)와 클라이언트 IP를 자동으로 함께 남긴다.
 * target에는 비밀값이 남지 않도록 API 키 원문 모양의 문자열을 접두사만 남기고 가린다.
 */
@Service
public class AuditService {

    static final int MAX_TARGET = 300;
    static final int MAX_LIMIT = 200;

    /** vg_live_xxxx / vg_test_xxxx 형태의 키 원문. 앞 12자(접두사)만 남기고 나머지는 가린다. */
    private static final Pattern RAW_KEY = Pattern.compile("vg_(?:live|test)_[A-Za-z0-9_]{9,}");

    private final JdbcClient jdbc;

    public AuditService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void record(String tenantId, String actor, AuditAction action, String target) {
        record(tenantId, actor, action, AuditResult.SUCCESS, target);
    }

    public void record(String tenantId, String actor, AuditAction action, AuditResult result, String target) {
        jdbc.sql("""
                INSERT INTO audit_log (tenant_id, actor, action, result, target, request_id, ip)
                VALUES (:t, :a, :act, :res, :target, :rid, :ip)""")
                .param("t", tenantId).param("a", actor).param("act", action.name())
                .param("res", result.name()).param("target", redact(target))
                .param("rid", MDC.get("requestId")).param("ip", currentIp())
                .update();
    }

    /** 최근 기록(최신순). limit은 1~200으로 제한한다. */
    public List<AuditEntry> recent(String tenantId, int limit) {
        return jdbc.sql("""
                SELECT id, tenant_id, actor, action, result, target, request_id, ip, created_at
                FROM audit_log WHERE tenant_id = :t ORDER BY id DESC LIMIT :n""")
                .param("t", tenantId).param("n", Math.max(1, Math.min(limit, MAX_LIMIT)))
                .query((rs, i) -> new AuditEntry(rs.getLong("id"), rs.getString("tenant_id"), rs.getString("actor"),
                        rs.getString("action"), rs.getString("result"), rs.getString("target"),
                        rs.getString("request_id"), rs.getString("ip"),
                        rs.getTimestamp("created_at").toLocalDateTime()))
                .list();
    }

    static String redact(String target) {
        if (target == null) {
            return null;
        }
        String masked = RAW_KEY.matcher(target).replaceAll(m -> m.group().substring(0, 12) + "…");
        return masked.length() > MAX_TARGET ? masked.substring(0, MAX_TARGET) : masked;
    }

    /**
     * 연결된 상대 주소. X-Forwarded-For는 클라이언트가 위조할 수 있어 쓰지 않는다
     * (프록시 뒤에 둘 때는 서버 설정으로 원격 주소를 맞춘다).
     */
    private static String currentIp() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            return req.getRemoteAddr();
        }
        return null;
    }
}
