package com.example.project.customer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

import com.example.project.external.auth.CurrentUser;
import com.example.project.external.auth.Role;

/** S5 Payment — สิทธิ์ดูข้อมูลการชำระตาม role */
class PaymentServiceTest {
    @Test // ลูกค้าเห็นแค่ของตัวเอง / ร้านเห็นแค่ของร้านตัวเอง / Admin เห็นทุกรายการ
    void viewPermissionsByRole() {
        var customer = new CurrentUser("CUS-001", "c", Set.of(Role.CUSTOMER), null);
        var other = new CurrentUser("CUS-002", "o", Set.of(Role.CUSTOMER), null);
        var shop = new CurrentUser("SR", "s", Set.of(Role.SHOP), "SHP-01");
        var admin = new CurrentUser("ADM", "a", Set.of(Role.ADMIN), null);
        assertThat(PaymentService.canView(customer, "CUS-001", "SHP-01")).isTrue();
        assertThat(PaymentService.canView(other, "CUS-001", "SHP-01")).isFalse();
        assertThat(PaymentService.canView(shop, "CUS-001", "SHP-01")).isTrue();
        assertThat(PaymentService.canView(shop, "CUS-001", "SHP-02")).isFalse();
        assertThat(PaymentService.canView(admin, "CUS-009", "SHP-09")).isTrue();
    }
}
