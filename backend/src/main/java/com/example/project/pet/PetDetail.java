package com.example.project.pet;

import java.util.List;

/** ข้อมูลที่ส่งให้หน้าโปรไฟล์: สัตว์ + อายุที่คำนวณ + สมุดวัคซีนพร้อมสถานะ + โน้ต */
public record PetDetail(Pet pet, Integer ageYears, Integer ageMonths,
                        List<VaccinationView> vaccinations, List<PetNote> notes) {
    public record VaccinationView(Vaccination vaccination, VaccineStatus status) {}
}
