package com.example.project.mock;

import java.util.Map;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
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

    public MockCurrentUserProvider(HttpServletRequest request) {
        this.request = request;
    }

    @Override
    public CurrentUser get() {
        String id = request.getHeader(HEADER);
        if (id == null || id.isBlank()) throw ApiException.unauthorized("กรุณาเข้าสู่ระบบ (mock: ส่ง header " + HEADER + ")");
        CurrentUser user = USERS.get(id.trim());
        if (user == null) throw ApiException.unauthorized("ไม่พบผู้ใช้ " + id + " (mock: ใช้ " + String.join(", ", USERS.keySet()) + ")");
        return user;
    }
}
