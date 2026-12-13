package com.example.project.shop;

import com.example.project.account.model.User;
import com.example.project.admin.platform.repository.PlatformSettingRepository;
import com.example.project.admin.verification.repository.ShopVerificationRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SingleShopPerAccountTest {
    private static final String OWNER_ID = "merchant-1";
    private final User owner = new User(OWNER_ID, null, null, null, null, null, List.of("SHOP"),
            "ACTIVE", null, null, null, null, null, null);
    private final ShopRepository repository = mock(ShopRepository.class);
    private final ShopService service = new ShopService(repository, null, null, null, null,
            mock(ShopVerificationRepository.class), mock(PlatformSettingRepository.class), null);

    @Test
    void newShopUsesAuthenticatedAccountForIdAndOwner() {
        var shop = new Shop("New shop");
        shop.setId("untrusted-id");
        shop.setOwnerId("untrusted-owner");
        when(repository.insert(shop)).thenReturn(shop);

        var saved = service.create(owner, shop);

        assertEquals(OWNER_ID, saved.getId());
        assertEquals(OWNER_ID, saved.getOwnerId());
    }

    @Test
    void existingShopWithLegacyIdBlocksAnotherCreation() {
        var legacy = new Shop("Existing shop");
        legacy.setId("legacy-shop-id");
        legacy.setOwnerId(OWNER_ID);
        when(repository.findFirstByOwnerIdOrderByCreatedAtAscIdAsc(OWNER_ID)).thenReturn(Optional.of(legacy));

        var extra = new Shop("Another shop");
        var error = assertThrows(ResponseStatusException.class, () -> service.create(owner, extra));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("legacy-shop-id", service.findOwnedShop(OWNER_ID).orElseThrow().getId());
        verify(repository, never()).insert(extra);
    }

    @Test
    void overlappingCreateReturnsConflictWhenAccountIdWasAlreadyInserted() {
        var extra = new Shop("Another shop");
        when(repository.insert(extra)).thenThrow(new DuplicateKeyException("duplicate account id"));

        var error = assertThrows(ResponseStatusException.class, () -> service.create(owner, extra));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }
}
