package com.example.project.pet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.project.booking.Booking;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.server.ResponseStatusException;

/** Unit test ของ PetService (S3): กฎตรวจข้อมูล สิทธิ์เจ้าของ ลบแบบซ่อน และสถานะวัคซีน */
@ExtendWith(MockitoExtension.class)
class PetServiceTest {

    private static final ZoneId BKK = ZoneId.of("Asia/Bangkok");

    @Mock PetRepository pets;
    @Mock VaccinationRepository vaccinations;
    @Mock PetNoteRepository notes;
    @Mock MongoTemplate mongo;

    PetService service;

    @BeforeEach
    void setUp() {
        service = new PetService(pets, vaccinations, notes, mongo);
    }

    private static LocalDate today() { return LocalDate.now(BKK); }
    private static int statusOf(ResponseStatusException e) { return e.getStatusCode().value(); }

    private static Pet validPet() {
        Pet p = new Pet();
        p.name = "Momo";
        p.species = "dog";
        p.weightKg = new BigDecimal("8.5");
        p.birthDate = LocalDate.of(2024, 5, 1);
        return p;
    }

    private static Pet ownedPet(String id, String ownerId) {
        Pet p = validPet();
        p.id = id;
        p.ownerId = ownerId;
        return p;
    }

    // ---------- สถานะวัคซีน: ตารางค่าขอบ (want/got) ----------

    @Test
    void vaccineStatus_boundaries() {
        LocalDate t = LocalDate.of(2026, 12, 17);
        assertEquals(VaccineStatus.NONE, PetService.statusOf(null, t));
        assertEquals(VaccineStatus.OVERDUE, PetService.statusOf(t.minusDays(1), t));
        assertEquals(VaccineStatus.DUE_SOON, PetService.statusOf(t, t));                 // ครบกำหนดวันนี้ ยังไม่เลย
        assertEquals(VaccineStatus.DUE_SOON, PetService.statusOf(t.plusDays(30), t));    // ขอบบน (30 วัน)
        assertEquals(VaccineStatus.OK, PetService.statusOf(t.plusDays(31), t));
    }

    // ---------- create ----------

    @Test
    void create_blankOwner_is400() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.create(" ", validPet()));
        assertEquals(400, statusOf(e));
    }

    @Test
    void create_blankName_is400() {
        Pet p = validPet();
        p.name = "  ";
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.create("u1", p))));
    }

    @Test
    void create_blankSpecies_is400() {
        Pet p = validPet();
        p.species = null;
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.create("u1", p))));
    }

    @Test
    void create_weightZeroOrNegative_is400() {
        Pet zero = validPet();
        zero.weightKg = BigDecimal.ZERO;
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.create("u1", zero))));
        Pet negative = validPet();
        negative.weightKg = new BigDecimal("-1");
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.create("u1", negative))));
    }

    @Test
    void create_birthDateTomorrow_is400() {
        Pet p = validPet();
        p.birthDate = today().plusDays(1);
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.create("u1", p))));
    }

    @Test
    void create_smallestValidWeightAndBirthToday_isSaved() {
        when(pets.save(any(Pet.class))).thenAnswer(i -> i.getArgument(0));
        Pet p = validPet();
        p.weightKg = new BigDecimal("0.1");   // ขอบล่างที่ยังใช้ได้
        p.birthDate = today();                // ขอบบนของวันเกิด

        Pet saved = service.create("u1", p);

        assertEquals("u1", saved.ownerId);
        assertNotNull(saved.createdAt);
        assertNull(saved.deletedAt);
    }

    // ---------- สิทธิ์เจ้าของ และลบแบบซ่อน ----------

    @Test
    void detail_otherOwner_is404() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.detail("u2", "p1"))));
    }

    @Test
    void detail_deletedOrMissingPet_is404() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.empty());
        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.detail("u1", "p1"))));
    }

    @Test
    void detail_computesAgeAndVaccineStatus() {
        Pet p = ownedPet("p1", "u1");
        p.birthDate = today().minusYears(2).minusMonths(7);
        Vaccination v = new Vaccination();
        v.vaccineName = "rabies";
        v.givenAt = today().minusDays(30);
        v.nextDueAt = today().plusDays(10);
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(p));
        when(vaccinations.findByPetIdOrderByGivenAtDesc("p1")).thenReturn(List.of(v));
        when(notes.findByPetIdOrderByCreatedAtDesc("p1")).thenReturn(List.of());

        PetDetail d = service.detail("u1", "p1");

        assertEquals(2, d.ageYears());
        assertEquals(7, d.ageMonths());
        assertEquals(VaccineStatus.DUE_SOON, d.vaccinations().get(0).status());
    }

    @Test
    void softDelete_setsDeletedAtInsteadOfRemoving() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));

        service.softDelete("u1", "p1");

        ArgumentCaptor<Pet> saved = ArgumentCaptor.forClass(Pet.class);
        verify(pets).save(saved.capture());
        assertNotNull(saved.getValue().deletedAt);
        verify(pets, never()).delete(any(Pet.class));
        verify(pets, never()).deleteById(any(String.class));
    }

    @Test
    void softDelete_otherOwner_is404AndNothingSaved() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.softDelete("u2", "p1"))));
        verify(pets, never()).save(any(Pet.class));
    }

    // ---------- วัคซีน ----------

    private Vaccination vaccine(LocalDate given, LocalDate nextDue) {
        Vaccination v = new Vaccination();
        v.vaccineName = "rabies";
        v.givenAt = given;
        v.nextDueAt = nextDue;
        return v;
    }

    @Test
    void addVaccination_givenTomorrow_is400() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        Vaccination v = vaccine(today().plusDays(1), null);
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addVaccination("u1", "p1", v))));
    }

    @Test
    void addVaccination_nextDueBeforeGiven_is400() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        Vaccination v = vaccine(today(), today().minusDays(1));
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addVaccination("u1", "p1", v))));
    }

    @Test
    void addVaccination_missingNameOrGivenDate_is400() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        Vaccination noName = vaccine(today(), null);
        noName.vaccineName = "";
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addVaccination("u1", "p1", noName))));
        Vaccination noDate = vaccine(null, null);
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addVaccination("u1", "p1", noDate))));
    }

    @Test
    void addVaccination_givenTodayAndNextDueSameDay_isSavedWithPetId() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        when(vaccinations.save(any(Vaccination.class))).thenAnswer(i -> i.getArgument(0));

        Vaccination saved = service.addVaccination("u1", "p1", vaccine(today(), today()));

        assertEquals("p1", saved.petId);
        assertNull(saved.id);
        assertNotNull(saved.createdAt);
    }

    @Test
    void addVaccination_otherOwner_is404() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        Vaccination v = vaccine(today(), null);
        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.addVaccination("u2", "p1", v))));
        verify(vaccinations, never()).save(any(Vaccination.class));
    }

    // ---------- โน้ต ----------

    @Test
    void addNote_missingTypeOrDetail_is400() {
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.of(ownedPet("p1", "u1")));
        PetNote noType = new PetNote();
        noType.detail = "x";
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addNote("u1", "p1", noType))));
        PetNote noDetail = new PetNote();
        noDetail.noteType = NoteType.ALLERGY;
        noDetail.detail = " ";
        assertEquals(400, statusOf(assertThrows(ResponseStatusException.class, () -> service.addNote("u1", "p1", noDetail))));
    }

    // ---------- ร้านดูข้อมูลสัตว์ ----------

    @Test
    void shopView_withoutBooking_is403() {
        when(mongo.exists(any(Query.class), eq(Booking.class))).thenReturn(false);
        assertEquals(403, statusOf(assertThrows(ResponseStatusException.class, () -> service.detailForShop("shop1", "p1"))));
    }

    @Test
    void shopView_withBookingButPetDeleted_is404() {
        when(mongo.exists(any(Query.class), eq(Booking.class))).thenReturn(true);
        when(pets.findByIdAndDeletedAtIsNull("p1")).thenReturn(Optional.empty());
        assertEquals(404, statusOf(assertThrows(ResponseStatusException.class, () -> service.detailForShop("shop1", "p1"))));
    }
}
