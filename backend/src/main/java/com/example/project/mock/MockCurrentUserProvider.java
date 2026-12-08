package com.example.project.mock;

import java.util.Map;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.account.service.AccountAccess;
import com.example.project.common.ApiException;
import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.CurrentUserProvider;
import com.example.project.external.auth.Role;

/**
 * ⚠️ MOCK — แทนระบบ Login ของเพื่อนชั่วคราว
 * เลือกผู้ใช้ด้วย header  X-Mock-User: <userId>  เช่น OWN-001
 */
@Component
public class MockCurrentUserProvider implements CurrentUserProvider {
    public static final String HEADER = "X-Mock-User";

    private static final Map<String, CurrentUser> USERS = Map.of(
        "CUS-001", new CurrentUser("CUS-001", "คุณพิมพ์ชนก วงศ์สุวรรณ", Set.of(Role.CUSTOMER), null),
        "CUS-002", new CurrentUser("CUS-002", "คุณมานพ ทองดี", Set.of(Role.CUSTOMER), null),
        "ADM-001", new CurrentUser("ADM-001", "คุณธนวัฒน์ ใจดี", Set.of(Role.ADMIN), null),
        "OWN-001", new CurrentUser("OWN-001", "คุณอรอนงค์ ศรีสุข", Set.of(Role.OWNER), null),
        "SHOPREP-01", new CurrentUser("SHOPREP-01", "คุณวรรณิศา สุขใจ", Set.of(Role.SHOP), "SHP-01")
    );

    private final HttpServletRequest request;
    private final AccountAccess accountAccess;

    public MockCurrentUserProvider(HttpServletRequest request, AccountAccess accountAccess) {
        this.request = request;
        this.accountAccess = accountAccess;
    }

    @Override
    public CurrentUser get() {
        String id = request.getHeader(HEADER);
        if (id == null || id.isBlank()) {
            return sessionAdmin();
        }
        CurrentUser user = USERS.get(id.trim());
        if (user == null) throw ApiException.unauthorized("ไม่พบผู้ใช้ " + id + " (mock: ใช้ " + String.join(", ", USERS.keySet()) + ")");
        return user;
    }

    private CurrentUser sessionAdmin() {
        if (!Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod())
                && !"1".equals(request.getHeader("X-Pewfect-Request"))) {
            throw ApiException.forbidden("คำขอไม่ถูกต้อง");
        }
        try {
            var account = accountAccess.requireAdmin(request);
            return new CurrentUser(account.id(), account.fullName(), Set.of(Role.ADMIN), null);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode().equals(HttpStatus.UNAUTHORIZED)) throw ApiException.unauthorized(e.getReason());
            if (e.getStatusCode().equals(HttpStatus.FORBIDDEN)) throw ApiException.forbidden(e.getReason());
            throw e;
        }
    }
}
