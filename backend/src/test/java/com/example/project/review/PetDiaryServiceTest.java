package com.example.project.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import com.example.project.booking.Booking;
import com.example.project.diary.DiaryUpdate;
import com.example.project.diary.DiaryUpdateRepository;
import com.example.project.placeholder.DemoShopRepository;

class PetDiaryServiceTest {
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final DiaryUpdateRepository diaries = mock(DiaryUpdateRepository.class);
    private final DemoShopRepository shops = mock(DemoShopRepository.class);
    private final PetDiaryService service = new PetDiaryService(mongo, diaries, shops);

    @Test
    void groupsDiaryByBookingNewestFirstAndSkipsBookingsWithoutPosts() {
        Booking older = booking("b1", Instant.parse("2026-11-01T03:00:00Z"));
        Booking newer = booking("b2", Instant.parse("2026-12-01T03:00:00Z"));
        Booking empty = booking("b3", Instant.parse("2026-12-05T03:00:00Z"));
        when(mongo.find(any(Query.class), eq(Booking.class))).thenReturn(List.of(older, newer, empty));
        when(diaries.findByBookingIdOrderByCreatedAtDesc("b1")).thenReturn(List.of(new DiaryUpdate("b1", null, "อาบน้ำเสร็จ", Instant.now())));
        when(diaries.findByBookingIdOrderByCreatedAtDesc("b2")).thenReturn(List.of(
                new DiaryUpdate("b2", "/api/media/a.jpg", "รูป", Instant.now()), new DiaryUpdate("b2", null, "ข้อความ", Instant.now())));
        when(diaries.findByBookingIdOrderByCreatedAtDesc("b3")).thenReturn(List.of());
        when(shops.findById("s1")).thenReturn(Optional.empty());

        var groups = service.diaryOf("p1", null);

        assertThat(groups).extracting(PetDiaryService.PetDiaryGroup::bookingId).containsExactly("b2", "b1");
        assertThat(groups.get(0).entryCount()).isEqualTo(2);
        assertThat(groups.get(0).mediaCount()).isEqualTo(1);
    }

    @Test
    void staffSeeOnlyTheirOwnShop() {
        when(mongo.find(any(Query.class), eq(Booking.class))).thenReturn(List.of());
        service.diaryOf("p1", "s1");
        ArgumentCaptor<Query> query = ArgumentCaptor.forClass(Query.class);
        org.mockito.Mockito.verify(mongo).find(query.capture(), eq(Booking.class));
        assertThat(query.getValue().getQueryObject().get("shopId")).isEqualTo("s1");
        assertThat(query.getValue().getQueryObject().get("items.petId")).isEqualTo("p1");
    }

    private static Booking booking(String id, Instant createdAt) {
        Booking b = new Booking();
        b.id = id;
        b.shopId = "s1";
        b.createdAt = createdAt;
        return b;
    }
}
