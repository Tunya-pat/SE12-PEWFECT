package com.example.project.diary;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * เก็บไฟล์รูป/วิดีโอของไดอารี่ไว้ในโฟลเดอร์บนเครื่อง (ค่าเริ่มต้น backend/uploads)
 * ฐานข้อมูลเก็บเฉพาะ media_url ถ้าภายหลังย้ายไปใช้ cloud storage แก้เฉพาะคลาสนี้
 */
@Component
public class MediaStorage {
    static final String UNSUPPORTED_MESSAGE =
            "ไม่รองรับรูปแบบไฟล์นี้ ระบบรองรับเฉพาะไฟล์รูปภาพ (JPG, PNG) และวิดีโอ (MP4)";
    private static final Map<String, MediaType> ALLOWED = Map.of(
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "png", MediaType.IMAGE_PNG,
            "mp4", MediaType.parseMediaType("video/mp4"));

    private final Path root;

    public MediaStorage(@Value("${app.upload-dir:uploads}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
    }

    /** ตรวจนามสกุล + Content-Type แล้วบันทึกด้วยชื่อสุ่ม คืนค่า URL สำหรับเปิดไฟล์ */
    public String save(MultipartFile file) {
        String ext = extensionOf(file.getOriginalFilename());
        MediaType allowed = ALLOWED.get(ext);
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (allowed == null || !contentType.equals(allowed.toString())) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, UNSUPPORTED_MESSAGE);
        }
        String name = UUID.randomUUID() + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(root);
            Files.copy(in, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "บันทึกไฟล์ไม่สำเร็จ");
        }
        return "/api/media/" + name;
    }

    public Resource load(String fileName) {
        Path path = root.resolve(fileName).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบไฟล์");
        }
        return new PathResource(path);
    }

    public MediaType typeOf(String fileName) {
        return ALLOWED.getOrDefault(extensionOf(fileName), MediaType.APPLICATION_OCTET_STREAM);
    }

    public static boolean isVideo(String url) {
        return url != null && url.toLowerCase(Locale.ROOT).endsWith(".mp4");
    }

    private static String extensionOf(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
