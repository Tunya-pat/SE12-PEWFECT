package com.example.project.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.project.account.model.User;
import com.example.project.admin.moderation.model.DisputeCase;
import com.example.project.admin.verification.model.ShopVerification;
import com.example.project.booking.BookingRepository;
import com.example.project.payment.repository.PaymentRepository;
import com.example.project.portal.PortalService.Closure;
import com.example.project.shop.ShopService;
import com.mongodb.client.result.UpdateResult;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.ReplaceOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

class AccountPortalTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final PortalService portal = new PortalService(mongo, mock(BookingRepository.class),
            mock(PaymentRepository.class), mock(ShopService.class));
    private final User merchant = account("shop-1", "shop");
    private final User customer = account("customer-1", "customer");

    // Account TC-11 (U6) เอกสารไม่ครบต้องได้ 400 ก่อนสร้างคำขอ
    @Test
    void tc11_incompleteVerificationDoesNotSaveFilesOrRequest() {
        assertThat(assertThrows(ResponseStatusException.class,
                () -> portal.verify(merchant, "1234567890", "Merchant Name", fourFiles().subList(0, 3)))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(mongo, never()).insertAll(any());
        verify(mongo, never()).insert(any(ShopVerification.class));
    }

    // Account TC-12 (U9) ร้านเห็นเหตุผลที่ถูกขอแก้ไขและส่งใหม่เพื่อกลับเป็น PENDING ได้
    @Test
    void tc12_changesRequestedShowsReasonAndAllowsResubmission() throws Exception {
        var previous = new ShopVerification(merchant.id(), merchant.id(), List.of("old-file"),
                "CHANGES_REQUESTED", "Upload a readable copy", "admin-1", NOW, NOW, "1234567890", "Merchant");
        when(mongo.findById(merchant.id(), ShopVerification.class)).thenReturn(previous);
        when(mongo.replace(any(Query.class), any(ShopVerification.class), any(ReplaceOptions.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertThat(portal.verification(merchant).rejectionReason()).isEqualTo("Upload a readable copy");
        var result = portal.verify(merchant, "1234567890", "Merchant Name", fourFiles());

        assertThat(result.status()).isEqualTo("PENDING");
        assertThat(result.rejectionReason()).isNull();
        assertThat(result.documentUrls()).doesNotContain("old-file");
        var query = ArgumentCaptor.forClass(Query.class);
        verify(mongo).replace(query.capture(), eq(result), any(ReplaceOptions.class));
        assertThat(query.getValue().getQueryObject()).containsEntry("status", "CHANGES_REQUESTED");
    }

    // Account TC-13 (U10) มีข้อพิพาทค้างต้องได้ 409 และไม่มีคำขอปิดบัญชีใหม่
    @Test
    void tc13_openDisputeBlocksClosureRequest() {
        when(mongo.count(any(Query.class), eq(DisputeCase.class))).thenReturn(1L);

        assertThat(assertThrows(ResponseStatusException.class, () -> portal.requestClosure(customer))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(mongo, never()).upsert(any(Query.class), any(Update.class), eq(Closure.class));
    }

    private static List<MultipartFile> fourFiles() {
        return List.of(pdf("id.pdf"), pdf("shop.pdf"), pdf("license.pdf"), pdf("signature.pdf"));
    }

    private static MockMultipartFile pdf(String filename) {
        return new MockMultipartFile("files", filename, "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
    }

    private static User account(String id, String role) {
        return new User(id, id + "@example.com", "0891234567", "test-hash", id, "", List.of(role),
                "ACTIVE", "LOCAL", null, null, null, NOW, NOW);
    }
}
