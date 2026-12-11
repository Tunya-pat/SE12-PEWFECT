package com.example.project.review;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.example.project.review.PetDiaryService.PetDiaryGroup;

/** API ประวัติไดอารี่ในหน้า Pet Profile */
@RestController
@RequestMapping("/api")
public class PetDiaryController {
    private final PetDiaryService service;

    public PetDiaryController(PetDiaryService service) { this.service = service; }

    /** GET /api/pets/{petId}/diary?shopId= (shopId ไม่บังคับ: พนักงานส่งมาเพื่อดูเฉพาะร้านตัวเอง) */
    @GetMapping("/pets/{petId}/diary")
    public List<PetDiaryGroup> diary(@PathVariable String petId, @RequestParam(required = false) String shopId) {
        return service.diaryOf(petId, shopId);
    }
}
