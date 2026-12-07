package com.example.project.placeholder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** PLACEHOLDER — ตาราง Shop ของทีมร้านค้า */
@Document(collection = "shops")
public class Shop {
    @Id
    private String id;
    private String name;

    public Shop() {}

    public Shop(String name) { this.name = name; }

    public String getId() { return id; }
    public String getName() { return name; }
}
