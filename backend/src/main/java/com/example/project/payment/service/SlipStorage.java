package com.example.project.payment.service;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.common.ApiException;

/**
 * เก็บไฟล์สลิปใน MongoDB (GridFS) — ไม่ต้องตั้งโฟลเดอร์บน server และย้ายเครื่อง/รันใน Docker ได้เลย
 */
@Component
public class SlipStorage {
    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private final GridFsTemplate gridFs;

    public SlipStorage(GridFsTemplate gridFs) {
        this.gridFs = gridFs;
    }

    /** ตรวจชนิดไฟล์จากเนื้อไฟล์จริง (magic bytes) ไม่เชื่อนามสกุลหรือ Content-Type ที่ส่งมา */
    public static String detectContentType(byte[] head) {
        if (startsWith(head, PNG)) return "image/png";
        if (startsWith(head, JPEG)) return "image/jpeg";
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }

    public record StoredSlip(String fileId, String contentType) {}

    /** ไฟล์สลิปที่ผ่านการตรวจชนิด/ขนาดแล้ว (ยังไม่ได้บันทึก) */
    public record SlipUpload(byte[] bytes, String contentType, String originalFilename) {}

    public SlipUpload validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("SLIP_REQUIRED", "กรุณาแนบไฟล์สลิป");
        if (file.getSize() > MAX_BYTES) throw ApiException.badRequest("SLIP_TOO_LARGE", "ไฟล์มีขนาดเกิน 5 MB");
        try {
            byte[] bytes = file.getBytes();
            String contentType = detectContentType(Arrays.copyOf(bytes, Math.min(bytes.length, 8)));
            if (contentType == null) throw ApiException.badRequest("SLIP_INVALID_TYPE", "รองรับเฉพาะไฟล์ JPG, JPEG และ PNG เท่านั้น");
            return new SlipUpload(bytes, contentType, file.getOriginalFilename());
        } catch (IOException e) {
            throw new IllegalStateException("อ่านไฟล์สลิปไม่สำเร็จ", e);
        }
    }

    public StoredSlip store(SlipUpload slip, String paymentId) {
        String filename = "slip-" + paymentId + (slip.contentType().equals("image/png") ? ".png" : ".jpg");
        ObjectId id = gridFs.store(new java.io.ByteArrayInputStream(slip.bytes()), filename, slip.contentType(),
            new Document("paymentId", paymentId).append("originalName", slip.originalFilename()));
        return new StoredSlip(id.toHexString(), slip.contentType());
    }

    public Optional<InputStream> open(String fileId) {
        var file = gridFs.findOne(query(where("_id").is(new ObjectId(fileId))));
        if (file == null) return Optional.empty();
        try {
            GridFsResource resource = gridFs.getResource(file);
            return Optional.of(resource.getInputStream());
        } catch (IOException e) {
            throw new IllegalStateException("เปิดไฟล์สลิปไม่สำเร็จ", e);
        }
    }

    public void delete(String fileId) {
        gridFs.delete(query(where("_id").is(new ObjectId(fileId))));
    }
}
