package com.example.project.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.project.account.model.User;
import com.example.project.account.service.AccountAccess;
import com.example.project.account.service.AccountService;
import com.example.project.admin.policy.service.FeePolicyService;
import com.example.project.admin.verification.model.ShopVerification;
import com.example.project.portal.AdminPortalController.Grants;
import com.example.project.portal.AdminPortalController.WithNote;
import com.example.project.shop.Shop;
import com.mongodb.client.result.UpdateResult;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class AdminPortalTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private final User admin = new User("admin-1", "admin@example.com", "", "test-hash", "Test Admin", "",
            List.of("admin"), "ACTIVE", "LOCAL", null, null, null, NOW, NOW);
    private final AccountAccess access = mock(AccountAccess.class);
    private final AccountService accounts = mock(AccountService.class);
    private final PortalService portal = mock(PortalService.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final FeePolicyService fees = mock(FeePolicyService.class);
    private final AdminPortalController controller = new AdminPortalController(access, accounts, portal, mongo, fees);
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void signInAdmin() {
        when(access.requireAdmin(request)).thenReturn(admin);
    }

    // Admin TC-12 (U1) อนุมัติคำขอ PENDING แล้วเปิดร้านและบันทึกประวัติ
    @Test
    void tc12_approvalOpensShopAndRecordsVerificationEvent() {
        when(mongo.updateFirst(any(), any(), eq(ShopVerification.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        controller.reviewShop("shop-1", new WithNote("APPROVED", "Documents checked", null), request);

        var query = ArgumentCaptor.forClass(Query.class);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).updateFirst(query.capture(), update.capture(), eq(ShopVerification.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("id", "shop-1").containsEntry("status", "PENDING");
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("status", "APPROVED").containsEntry("reviewedBy", admin.id());
        verify(mongo).updateFirst(any(Query.class), update.capture(), eq(Shop.class));
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class)).containsEntry("status", Shop.Status.OPEN);
        verify(portal).recordVerificationEvent("shop-1", "APPROVED", "Documents checked");
        verify(portal).audit(admin, "APPROVED", "SHOP_VERIFICATION", "shop-1");
    }

    // Admin TC-13 (U15) สิทธิ์นอกเหนือจาก FAQ และ Ticket ต้องได้ 400 โดยไม่แก้บัญชีเจ้าหน้าที่
    @Test
    void tc13_invalidStaffPermissionDoesNotChangeAccount() {
        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.grants("staff-1", new Grants(true, List.of("tickets", "invalid")), request))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(accounts, mongo, portal);
    }
}
