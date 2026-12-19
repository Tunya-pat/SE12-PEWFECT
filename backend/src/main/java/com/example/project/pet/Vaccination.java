package com.example.project.pet;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.time.LocalDate;

/** วัคซีน 1 เข็มของสัตว์ 1 ตัว */
@Document("vaccinations")
public class Vaccination {
    @Id public String id;
    public String petId;
    public String vaccineName;
    public LocalDate givenAt;     // วันที่ฉีด
    public LocalDate nextDueAt;   // วันครบกำหนดเข็มถัดไป (ว่างได้)
    public String documentUrl;
    public String note;
    public Instant createdAt;
}
