package com.example.project.external.auth;

import java.util.Arrays;
import java.util.Set;
import com.example.project.common.ApiException;

/** ผู้ใช้ที่เรียก API อยู่ (shopId มีเฉพาะผู้แทนร้านค้า) */
public record CurrentUser(String userId, String name, Set<Role> roles, String shopId) {
    public boolean hasAnyRole(Role... allowed) {
        return Arrays.stream(allowed).anyMatch(roles::contains);
    }

    /** ใช้ต้นเมธอดใน controller/service: ไม่มีสิทธิ์ → 403 */
    public CurrentUser require(Role... allowed) {
        if (!hasAnyRole(allowed)) throw ApiException.forbidden("ไม่มีสิทธิ์ใช้งานส่วนนี้");
        return this;
    }
}
