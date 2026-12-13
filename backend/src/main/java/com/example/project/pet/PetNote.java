package com.example.project.pet;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;

/** โรคประจำตัว อาการแพ้ หรือข้อควรระวัง */
@Document("pet_notes")
public class PetNote {
    @Id public String id;
    public String petId;
    public NoteType noteType;
    public String detail;
    public Instant createdAt;
}
