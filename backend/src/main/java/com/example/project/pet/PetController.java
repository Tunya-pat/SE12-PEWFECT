package com.example.project.pet;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * ชั่วคราว: ownerId รับผ่าน parameter เพราะระบบล็อกอิน (S1) ยังไม่เสร็จ
 * ภายหลังต้องดึงจาก JWT แทน
 */
@RestController
@RequestMapping("/api")
public class PetController {

    private final PetService service;

    public PetController(PetService service) { this.service = service; }

    @PostMapping("/pets")
    @ResponseStatus(HttpStatus.CREATED)
    public Pet create(@RequestParam("ownerId") String ownerId, @RequestBody Pet pet) {
        return service.create(ownerId, pet);
    }

    @GetMapping("/pets")
    public List<Pet> list(@RequestParam("ownerId") String ownerId) {
        return service.list(ownerId);
    }

    @GetMapping("/pets/{id}")
    public PetDetail detail(@PathVariable("id") String id, @RequestParam("ownerId") String ownerId) {
        return service.detail(ownerId, id);
    }

    @PutMapping("/pets/{id}")
    public Pet update(@PathVariable("id") String id, @RequestParam("ownerId") String ownerId, @RequestBody Pet pet) {
        return service.update(ownerId, id, pet);
    }

    @DeleteMapping("/pets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") String id, @RequestParam("ownerId") String ownerId) {
        service.softDelete(ownerId, id);
    }

    @PostMapping("/pets/{id}/vaccinations")
    @ResponseStatus(HttpStatus.CREATED)
    public Vaccination addVaccination(@PathVariable("id") String id, @RequestParam("ownerId") String ownerId,
                                      @RequestBody Vaccination v) {
        return service.addVaccination(ownerId, id, v);
    }

    @PostMapping("/pets/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public PetNote addNote(@PathVariable("id") String id, @RequestParam("ownerId") String ownerId,
                           @RequestBody PetNote n) {
        return service.addNote(ownerId, id, n);
    }

    /** ร้านดูข้อมูลสัตว์ที่มีการจองกับร้านนี้ */
    @GetMapping("/shops/{shopId}/pets/{petId}")
    public PetDetail forShop(@PathVariable("shopId") String shopId, @PathVariable("petId") String petId) {
        return service.detailForShop(shopId, petId);
    }
}
