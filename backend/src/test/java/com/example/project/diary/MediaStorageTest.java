package com.example.project.diary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class MediaStorageTest {
    @TempDir
    Path dir;

    @Test
    void savesPngAndReturnsMediaUrl() {
        MediaStorage storage = new MediaStorage(dir.toString());
        String url = storage.save(new MockMultipartFile("file", "dog.PNG", "image/png", new byte[] {1, 2, 3}));
        assertThat(url).startsWith("/api/media/").endsWith(".png");
        assertThat(Files.exists(dir.resolve(url.substring("/api/media/".length())))).isTrue();
    }

    @Test
    void rejectsDocumentsAndArchives() {
        MediaStorage storage = new MediaStorage(dir.toString());
        assertThatThrownBy(() -> storage.save(new MockMultipartFile("file", "report.pdf", "application/pdf", new byte[] {1})))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("ไม่รองรับรูปแบบไฟล์นี้");
        assertThatThrownBy(() -> storage.save(new MockMultipartFile("file", "fake.png", "application/zip", new byte[] {1})))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void cannotReadOutsideUploadFolder() {
        MediaStorage storage = new MediaStorage(dir.toString());
        assertThatThrownBy(() -> storage.load("../secret.txt")).isInstanceOf(ResponseStatusException.class);
    }
}
