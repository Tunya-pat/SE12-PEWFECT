package com.example.project.account.service;

import com.example.project.account.model.User.ProfileImage;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

final class ProfileImages {
    private static final int MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    private static final long MAX_PIXELS = 24_000_000;
    private static final int AVATAR_SIZE = 384;

    private ProfileImages() {}

    static ProfileImage read(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_UPLOAD_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "เลือกรูปขนาดไม่เกิน 2 MB");
        }
        try (var input = new MemoryCacheImageInputStream(file.getInputStream())) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalidImage();
            var reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "png").contains(format)) throw invalidImage();
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) throw invalidImage();

                int side = Math.min(width, height);
                int size = Math.min(side, AVATAR_SIZE);
                var parameters = reader.getDefaultReadParam();
                parameters.setSourceRegion(new Rectangle((width - side) / 2, (height - side) / 2, side, side));
                int step = Math.max(1, side / AVATAR_SIZE);
                parameters.setSourceSubsampling(step, step, 0, 0);
                BufferedImage original = reader.read(0, parameters);
                int type = format.equals("png") ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
                BufferedImage thumbnail = new BufferedImage(size, size, type);
                var graphics = thumbnail.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(original, 0, 0, size, size, null);
                } finally {
                    graphics.dispose();
                }
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(thumbnail, format, output)) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "เตรียมรูปโปรไฟล์ไม่สำเร็จ");
                }
                return new ProfileImage("image/" + format, output.toByteArray(), UUID.randomUUID().toString());
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw invalidImage();
        }
    }

    private static ResponseStatusException invalidImage() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "กรุณาเลือกไฟล์ JPG หรือ PNG ที่เปิดได้และมีขนาดภาพไม่เกิน 24 ล้านพิกเซล");
    }
}
