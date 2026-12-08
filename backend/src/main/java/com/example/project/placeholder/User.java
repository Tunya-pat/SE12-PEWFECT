package com.example.project.placeholder;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** PLACEHOLDER — ตาราง User ของทีมระบบสมาชิก ใช้เป็นต้นทางของ sender_id / customer_id */
@Document(collection = "demo_users")
public class User {
    @Id
    private String id;
    private String name;
    private UserRole role;
    /** ร้านที่พนักงานสังกัด (ใช้เฉพาะ STAFF) */
    private String shopId;

    public User() {}

    public User(String name, UserRole role, String shopId) {
        this(null, name, role, shopId);
    }

    User(String id, String name, UserRole role, String shopId) {
        this.id = id;
        this.name = name;
        this.role = role;
        this.shopId = shopId;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public UserRole getRole() { return role; }
    public String getShopId() { return shopId; }
}
