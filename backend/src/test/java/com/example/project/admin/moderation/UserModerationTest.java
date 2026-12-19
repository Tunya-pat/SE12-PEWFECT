package com.example.project.admin.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.project.account.model.User;
import com.example.project.account.repository.UserRepository;
import com.example.project.account.service.AccountAccess;
import com.example.project.admin.audit.model.AuditLog;
import com.example.project.admin.moderation.controller.UserModerationController;
import com.example.project.admin.moderation.controller.UserModerationController.StatusInput;
import com.example.project.admin.moderation.service.UserModerationService;
import com.example.project.admin.moderation.service.UserModerationService.AccountRow;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

class UserModerationTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private final UserRepository users = mock(UserRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final AccountAccess access = new AccountAccess(users);
    private final UserModerationController controller =
            new UserModerationController(access, new UserModerationService(users, mongo));
    private final User admin = user("admin-1", "admin", "ACTIVE", null, "v1");
    private final User customer = user("customer-1", "customer", "ACTIVE", null, "v1");
    private final User merchant = user("shop-1", "MERCHANT", "ACTIVE", null, "v1");

    // Admin TC-01 (U2) แอดมินเห็นรายการบัญชีลูกค้าและร้านค้าพร้อมบทบาทและสถานะ
    @Test
    void tc01_adminCanListCustomerAndMerchantAccounts() {
        var request = signIn(admin);
        when(users.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(customer, merchant)));

        assertThat(controller.users(request)).extracting(AccountRow::id, AccountRow::role, AccountRow::status)
                .containsExactly(tuple(customer.id(), "customer", "ACTIVE"), tuple(merchant.id(), "shop", "ACTIVE"));
    }

    // Admin TC-02 (U2) ลูกค้าสั่งระงับบัญชีร้านค้าต้องได้ 403 และไม่มีการแก้ไขข้อมูล
    @Test
    void tc02_customerCannotSuspendMerchant() {
        var request = signIn(customer);

        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.changeStatus(merchant.id(), new StatusInput("SUSPENDED", "Policy violation"), request))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(mongo);
    }

    // Admin TC-03 (U2) แอดมินระงับร้านค้าพร้อมเหตุผล บันทึก Audit Log และทำให้ Session เดิมใช้ไม่ได้
    @Test
    void tc03_adminSuspendsMerchantAndRecordsReasonInAuditLog() {
        var request = signIn(admin);
        var shopRequest = signIn(merchant);
        var suspended = user(merchant.id(), "MERCHANT", "SUSPENDED", "Policy violation", "v2");
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(User.class))).thenReturn(suspended);

        var result = controller.changeStatus(merchant.id(), new StatusInput("SUSPENDED", " Policy violation "), request);

        assertThat(result.status()).isEqualTo("SUSPENDED");
        assertThat(result.reason()).isEqualTo("Policy violation");
        var query = ArgumentCaptor.forClass(Query.class);
        var update = ArgumentCaptor.forClass(Update.class);
        verify(mongo).findAndModify(query.capture(), update.capture(), any(FindAndModifyOptions.class), eq(User.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("id", merchant.id()).containsEntry("status", "ACTIVE");
        Document changes = update.getValue().getUpdateObject().get("$set", Document.class);
        assertThat(changes).containsEntry("status", "SUSPENDED").containsEntry("restrictionReason", "Policy violation");
        assertThat(changes.getString("authVersion")).isNotBlank().isNotEqualTo(merchant.authVersion());
        var audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(mongo).insert(audit.capture());
        assertThat(audit.getValue().actorId()).isEqualTo(admin.id());
        assertThat(audit.getValue().action()).isEqualTo("ACCOUNT_SUSPENDED");
        assertThat(audit.getValue().targetId()).isEqualTo(merchant.id());
        assertThat(audit.getValue().metadata()).containsEntry("reason", "Policy violation");
        when(users.findById(merchant.id())).thenReturn(Optional.of(suspended));
        assertThat(assertThrows(ResponseStatusException.class, () -> access.requireUser(shopRequest)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // Admin TC-04 (U2) คำสั่งระงับบัญชีผู้ดูแลระบบอีกคนต้องได้ 403 และไม่มีการแก้ไขข้อมูล
    @Test
    void tc04_adminCannotSuspendAnotherAdmin() {
        var request = signIn(admin);
        var target = user("admin-2", "SUPER_ADMIN", "ACTIVE", null, "v1");
        when(users.findById(target.id())).thenReturn(Optional.of(target));

        assertThat(assertThrows(ResponseStatusException.class,
                () -> controller.changeStatus(target.id(), new StatusInput("SUSPENDED", "Policy violation"), request))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(mongo);
    }

    private MockHttpServletRequest signIn(User user) {
        var request = new MockHttpServletRequest();
        when(users.findById(user.id())).thenReturn(Optional.of(user));
        access.signIn(request, user);
        return request;
    }

    private static User user(String id, String role, String status, String reason, String version) {
        return new User(id, id + "@example.com", "0891234567", "test-hash", id, "", List.of(role),
                status, "LOCAL", null, reason, version, NOW, NOW);
    }
}
