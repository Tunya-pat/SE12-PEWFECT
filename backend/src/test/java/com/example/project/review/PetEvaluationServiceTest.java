package com.example.project.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.TestBookings;
import com.example.project.booking.Booking;
import com.example.project.placeholder.DemoShopRepository;
import com.example.project.placeholder.DemoUserRepository;
import com.example.project.placeholder.PetProfile;
import com.example.project.placeholder.PetProfileRepository;
import com.example.project.placeholder.ServiceType;
import com.example.project.placeholder.User;
import com.example.project.placeholder.UserRole;
import com.example.project.review.ReviewViews.EvaluationView;
import com.example.project.review.ReviewViews.PetProfileView;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;

class PetEvaluationServiceTest {
    private PetEvaluationRepository evaluations;
    private ServiceStatusService status;
    private PetProfileRepository pets;
    private DemoUserRepository users;
    private PetEvaluationService service;

    @BeforeEach
    void setUp() {
        evaluations = mock(PetEvaluationRepository.class);
        status = mock(ServiceStatusService.class);
        pets = mock(PetProfileRepository.class);
        users = mock(DemoUserRepository.class);
        service = new PetEvaluationService(evaluations, mock(ContentReportRepository.class), status, pets, users, mock(DemoShopRepository.class));

        Booking booking = TestBookings.of("c1", "p1", "s1", ServiceType.GROOMING, Instant.now());
        booking.id = "b1";
        when(status.requireBooking("b1")).thenReturn(booking);
        when(status.currentStatus("b1")).thenReturn(Optional.of(ServiceStatus.COMPLETED));
        when(users.findById("st1")).thenReturn(Optional.of(new User("พนักงาน", UserRole.STAFF, "s1")));
        when(evaluations.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void savesAValidEvaluationForTheBookingPet() {
        EvaluationView saved = service.evaluate("b1", "st1", 5, 4, 3, " เรียบร้อยดี ");
        assertThat(saved.petId()).isEqualTo("p1");
        assertThat(saved.averageScore()).isEqualTo(4.0);
        assertThat(saved.note()).isEqualTo("เรียบร้อยดี");
    }

    @Test
    void rejectsScoresOutsideOneToFive() {
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 0, 4, 3, ""))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining(PetEvaluationService.INVALID_SCORE_MESSAGE);
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 5, 6, 3, "")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 5, 4, null, "")).isInstanceOf(ResponseStatusException.class);
        verify(evaluations, never()).save(any());
    }

    @Test
    void onlyStaffOfTheServingShopCanEvaluate() {
        when(users.findById("c1")).thenReturn(Optional.of(new User("ลูกค้า", UserRole.CUSTOMER, null)));
        when(users.findById("st2")).thenReturn(Optional.of(new User("พนักงานร้านอื่น", UserRole.STAFF, "s2")));
        assertThatThrownBy(() -> service.evaluate("b1", "c1", 5, 5, 5, "")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.evaluate("b1", "st2", 5, 5, 5, "")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void cannotEvaluateBeforeServiceIsCompleted() {
        when(status.currentStatus("b1")).thenReturn(Optional.of(ServiceStatus.GROOMING));
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 5, 5, 5, ""))
                .hasMessageContaining(PetEvaluationService.NOT_COMPLETED_MESSAGE);
        when(status.currentStatus("b1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 5, 5, 5, ""))
                .hasMessageContaining(PetEvaluationService.NOT_COMPLETED_MESSAGE);
    }

    @Test
    void cannotEvaluateTheSameBookingTwice() {
        when(evaluations.existsByBookingId("b1")).thenReturn(true);
        assertThatThrownBy(() -> service.evaluate("b1", "st1", 5, 5, 5, ""))
                .hasMessageContaining(PetEvaluationService.ALREADY_EVALUATED_MESSAGE);
    }

    @Test
    void petProfileShowsAveragesOfAllEvaluations() {
        when(pets.findById("p1")).thenReturn(Optional.of(new PetProfile("ปุยฝ้าย", "สุนัข", "c1")));
        when(evaluations.findByPetIdOrderByCreatedAtDesc("p1")).thenReturn(List.of(
                new PetEvaluation("b2", "p1", "s1", "st1", 4, 5, 5, "", Instant.now()),
                new PetEvaluation("b1", "p1", "s1", "st1", 3, 4, 4, "", Instant.now())));

        PetProfileView profile = service.profile("p1");

        assertThat(profile.evaluationCount()).isEqualTo(2);
        assertThat(profile.averageBehavior()).isEqualTo(3.5);
        assertThat(profile.averageFriendliness()).isEqualTo(4.5);
        assertThat(profile.averageOverall()).isEqualTo(4.2);
        assertThat(profile.evaluations()).hasSize(2);
    }

    @Test
    void petWithoutEvaluationsHasNoAverage() {
        when(pets.findById("p1")).thenReturn(Optional.of(new PetProfile("ปุยฝ้าย", "สุนัข", "c1")));
        assertThat(service.profile("p1").averageOverall()).isNull();
    }
}
