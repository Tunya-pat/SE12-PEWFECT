package com.example.project.placeholder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** PLACEHOLDER — ตาราง Pet Profile ของทีมโปรไฟล์สัตว์เลี้ยง */
@Document(collection = "pets")
public class PetProfile {
    @Id
    private String id;
    private String name;
    private String species;
    private String ownerId;

    public PetProfile() {}

    public PetProfile(String name, String species, String ownerId) {
        this(null, name, species, ownerId);
    }

    PetProfile(String id, String name, String species, String ownerId) {
        this.id = id;
        this.name = name;
        this.species = species;
        this.ownerId = ownerId;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getSpecies() { return species; }
    public String getOwnerId() { return ownerId; }
}
