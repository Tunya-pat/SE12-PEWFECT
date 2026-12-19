package com.example.project.diary;

import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class DiaryController {
    private final DiaryService service;
    private final MediaStorage storage;

    public DiaryController(DiaryService service, MediaStorage storage) {
        this.service = service;
        this.storage = storage;
    }

    @GetMapping("/bookings/{bookingId}/diary")
    public List<DiaryUpdate> history(@PathVariable String bookingId) {
        return service.history(bookingId);
    }

    /** multipart/form-data: file (jpg/png/mp4, ไม่บังคับ) + caption */
    @PostMapping(value = "/bookings/{bookingId}/diary", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DiaryUpdate post(@PathVariable String bookingId,
                            @RequestParam(required = false) MultipartFile file,
                            @RequestParam(required = false) String caption) {
        return service.post(bookingId, file, caption);
    }

    /** ร้านแก้ข้อความบรรยาย: { staffId, caption } (PLACEHOLDER: staffId จาก body จนกว่าจะมีระบบ login) */
    @PutMapping("/bookings/{bookingId}/diary/{diaryId}")
    public DiaryUpdate edit(@PathVariable String bookingId, @PathVariable String diaryId, @RequestBody EditCaption request) {
        return service.editCaption(bookingId, diaryId, request.staffId(), request.caption());
    }

    @DeleteMapping("/bookings/{bookingId}/diary/{diaryId}")
    public void delete(@PathVariable String bookingId, @PathVariable String diaryId, @RequestParam String staffId) {
        service.delete(bookingId, diaryId, staffId);
    }

    public record EditCaption(String staffId, String caption) {}

    @GetMapping("/media/{fileName:.+}")
    public ResponseEntity<Resource> media(@PathVariable String fileName) {
        return ResponseEntity.ok()
                .contentType(storage.typeOf(fileName))
                .cacheControl(CacheControl.noCache())
                .body(storage.load(fileName));
    }
}
