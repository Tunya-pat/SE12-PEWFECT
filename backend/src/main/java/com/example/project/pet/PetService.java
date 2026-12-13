package com.example.project.pet;

import com.example.project.booking.Booking;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

@Service
public class PetService {

    /** วัคซีนที่ครบกำหนดภายในกี่วันถือว่า "ใกล้ครบกำหนด" (ค่าเสนอ ทีมยังไม่ได้ตกลง) */
    static final int DUE_SOON_DAYS = 30;
    private static final ZoneId BKK = ZoneId.of("Asia/Bangkok");

    private final PetRepository pets;
    private final VaccinationRepository vaccinations;
    private final PetNoteRepository notes;
    private final MongoTemplate mongo;

    public PetService(PetRepository pets, VaccinationRepository vaccinations,
                      PetNoteRepository notes, MongoTemplate mongo) {
        this.pets = pets;
        this.vaccinations = vaccinations;
        this.notes = notes;
        this.mongo = mongo;
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, msg);
    }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static LocalDate today() { return LocalDate.now(BKK); }

    private static void validatePet(Pet p) {
        if (blank(p.name)) throw bad("ต้องระบุชื่อสัตว์");
        if (blank(p.species)) throw bad("ต้องระบุชนิดสัตว์");
        if (p.weightKg != null && p.weightKg.compareTo(BigDecimal.ZERO) <= 0) throw bad("น้ำหนักต้องมากกว่า 0");
        if (p.birthDate != null && p.birthDate.isAfter(today())) throw bad("วันเกิดต้องไม่เป็นอนาคต");
    }

    private static void copyFields(Pet from, Pet to) {
        to.name = from.name; to.species = from.species; to.breed = from.breed; to.sex = from.sex;
        to.birthDate = from.birthDate; to.weightKg = from.weightKg;
        to.coatType = from.coatType; to.photoUrl = from.photoUrl;
    }

    /** หาสัตว์ของเจ้าของคนนี้ ถ้าไม่ใช่ของเขาหรือถูกลบแล้วตอบ 404 เหมือนกัน (ไม่เปิดเผยว่ามีอยู่) */
    private Pet findOwned(String ownerId, String petId) {
        return pets.findByIdAndDeletedAtIsNull(petId)
                .filter(p -> Objects.equals(p.ownerId, ownerId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบสัตว์เลี้ยง"));
    }

    public Pet create(String ownerId, Pet req) {
        if (blank(ownerId)) throw bad("ต้องระบุ ownerId");
        validatePet(req);
        Pet p = new Pet();
        copyFields(req, p);
        p.ownerId = ownerId;
        p.createdAt = Instant.now();
        p.updatedAt = p.createdAt;
        return pets.save(p);
    }

    public List<Pet> list(String ownerId) {
        return pets.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(ownerId);
    }

    public PetDetail detail(String ownerId, String petId) {
        return buildDetail(findOwned(ownerId, petId));
    }

    public Pet update(String ownerId, String petId, Pet req) {
        Pet p = findOwned(ownerId, petId);
        validatePet(req);
        copyFields(req, p);
        p.updatedAt = Instant.now();
        return pets.save(p);
    }

    /** ลบแบบซ่อน: ใบจองเก่ายังอ้าง petId ได้ */
    public void softDelete(String ownerId, String petId) {
        Pet p = findOwned(ownerId, petId);
        p.deletedAt = Instant.now();
        p.updatedAt = p.deletedAt;
        pets.save(p);
    }

    public Vaccination addVaccination(String ownerId, String petId, Vaccination req) {
        Pet p = findOwned(ownerId, petId);
        if (blank(req.vaccineName)) throw bad("ต้องระบุชื่อวัคซีน");
        if (req.givenAt == null) throw bad("ต้องระบุวันที่ฉีด");
        if (req.givenAt.isAfter(today())) throw bad("วันที่ฉีดต้องไม่เป็นอนาคต");
        if (req.nextDueAt != null && req.nextDueAt.isBefore(req.givenAt)) throw bad("วันครบกำหนดต้องไม่ก่อนวันที่ฉีด");
        req.id = null;
        req.petId = p.id;
        req.createdAt = Instant.now();
        return vaccinations.save(req);
    }

    public PetNote addNote(String ownerId, String petId, PetNote req) {
        Pet p = findOwned(ownerId, petId);
        if (req.noteType == null) throw bad("ต้องระบุประเภทบันทึก");
        if (blank(req.detail)) throw bad("ต้องระบุรายละเอียด");
        req.id = null;
        req.petId = p.id;
        req.createdAt = Instant.now();
        return notes.save(req);
    }

    /** ร้านดูข้อมูลสัตว์ได้เฉพาะเมื่อมีใบจองของร้านนี้ที่มีสัตว์ตัวนี้ (ยังไม่แยกตามสถานะใบจอง) */
    public PetDetail detailForShop(String shopId, String petId) {
        boolean hasBooking = mongo.exists(
                new Query(Criteria.where("shopId").is(shopId).and("items.petId").is(petId)), Booking.class);
        if (!hasBooking) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ร้านนี้ไม่มีการจองของสัตว์ตัวนี้");
        }
        Pet p = pets.findByIdAndDeletedAtIsNull(petId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบสัตว์เลี้ยง"));
        return buildDetail(p);
    }

    static VaccineStatus statusOf(LocalDate nextDueAt, LocalDate today) {
        if (nextDueAt == null) return VaccineStatus.NONE;
        if (today.isAfter(nextDueAt)) return VaccineStatus.OVERDUE;
        if (!nextDueAt.isAfter(today.plusDays(DUE_SOON_DAYS))) return VaccineStatus.DUE_SOON;
        return VaccineStatus.OK;
    }

    private PetDetail buildDetail(Pet p) {
        LocalDate t = today();
        Integer years = null, months = null;
        if (p.birthDate != null) {
            Period age = Period.between(p.birthDate, t);
            years = age.getYears();
            months = age.getMonths();
        }
        List<PetDetail.VaccinationView> views = vaccinations.findByPetIdOrderByGivenAtDesc(p.id).stream()
                .map(v -> new PetDetail.VaccinationView(v, statusOf(v.nextDueAt, t))).toList();
        return new PetDetail(p, years, months, views, notes.findByPetIdOrderByCreatedAtDesc(p.id));
    }
}
