package com.example.project.admin.payout.service;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.gridfs.GridFsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import com.example.project.common.ApiException;

/** หลักฐานการโอนเงินให้ร้าน (JPG/PNG/PDF ≤ 5 MB) เก็บใน GridFS เหมือนสลิปลูกค้า */
@Component
public class TransferProofStorage {
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};

    private final GridFsTemplate gridFs;

    public TransferProofStorage(GridFsTemplate gridFs) {
        this.gridFs = gridFs;
    }

    public record ProofUpload(byte[] bytes, String contentType, String originalFilename) {}

    /** ตรวจชนิดจากเนื้อไฟล์จริง (magic bytes) */
    public  static String detectContentType(byte[] head) {
        if (startsWith(head, PNG)) return "image/png";
        if (startsWith(head, JPEG)) return "image/jpeg";
        if (startsWith(head, PDF)) return "application/pdf";
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }

    public ProofUpload validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw ApiException.badRequest("TRANSFER_PROOF_REQUIRED", "กรุณาแนบหลักฐานการโอน");
        if (file.getSize() > MAX_BYTES) throw ApiException.badRequest("TRANSFER_PROOF_TOO_LARGE", "ไฟล์มีขนาดเกิน 5 MB");
        try {
            byte[] bytes = file.getBytes();
            String type = detectContentType(Arrays.copyOf(bytes, Math.min(bytes.length, 8)));
            if (type == null) throw ApiException.badRequest("TRANSFER_PROOF_INVALID_TYPE", "รองรับเฉพาะไฟล์ JPG, PNG และ PDF เท่านั้น");
            return new ProofUpload(bytes, type, file.getOriginalFilename());
        } catch (IOException e) {
            throw new IllegalStateException("อ่านไฟล์หลักฐานการโอนไม่สำเร็จ", e);
        }
    }

    public String store(ProofUpload proof, String payoutId) {
        String ext = switch (proof.contentType()) {
            case "image/png" -> ".png";
            case "application/pdf" -> ".pdf";
            default -> ".jpg";
        };
        ObjectId id = gridFs.store(new ByteArrayInputStream(proof.bytes()), "payout-" + payoutId + ext, proof.contentType(),
            new Document("payoutId", payoutId).append("originalName", proof.originalFilename()));
        return id.toHexString();
    }

    public Optional<InputStream> open(String fileId) {
        var file = gridFs.findOne(query(where("_id").is(new ObjectId(fileId))));
        if (file == null) return Optional.empty();
        try {
            return Optional.of(gridFs.getResource(file).getInputStream());
        } catch (IOException e) {
            throw new IllegalStateException("เปิดไฟล์หลักฐานการโอนไม่สำเร็จ", e);
        }
    }

    public void delete(String fileId) {
        gridFs.delete(query(where("_id").is(new ObjectId(fileId))));
    }
}
