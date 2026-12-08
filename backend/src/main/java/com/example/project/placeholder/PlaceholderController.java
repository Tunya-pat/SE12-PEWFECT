package com.example.project.placeholder;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * PLACEHOLDER — ยังไม่มีระบบเข้าสู่ระบบ หน้าเว็บจึงดึงรายชื่อผู้ใช้ตัวอย่างไปให้เลือก "สวมบทบาท"
 * ลูกค้าหรือพนักงาน ลบ endpoint นี้เมื่อมีระบบ login ของทีมสมาชิกแล้ว
 */
@RestController
@RequestMapping("/api/placeholder")
public class PlaceholderController {
    private final DemoUserRepository users;

    public PlaceholderController(DemoUserRepository users) { this.users = users; }

    @GetMapping("/users")
    public List<User> users() { return users.findAll(); }
}
