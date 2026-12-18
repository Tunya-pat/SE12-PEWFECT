package com.example.project.diary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import com.example.project.chat.ChatService;
import com.example.project.chat.MessageType;
import com.example.project.servicestatus.ServiceStatus;
import com.example.project.servicestatus.ServiceStatusService;

/** U2 Upload Diary Post */
class DiaryServiceTest {
    private DiaryUpdateRepository diaries;
    private MediaStorage storage;
    private ServiceStatusService status;
    private ChatService chat;
    private DiaryService service;

    private final MockMultipartFile photo =
            new MockMultipartFile("file", "dog.png", "image/png", new byte[] {1, 2, 3});

    @BeforeEach
    void setUp() {
        diaries = mock(DiaryUpdateRepository.class);
        storage = mock(MediaStorage.class);
        status = mock(ServiceStatusService.class);
        chat = mock(ChatService.class);
        service = new DiaryService(diaries, storage, status, chat);
        when(diaries.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(storage.save(any())).thenReturn("/api/media/dog.png");
    }

    private void currentIs(ServiceStatus s) {
        when(status.currentStatus("b1")).thenReturn(Optional.ofNullable(s));
    }

    @Test
    void staffCanPostPhotoWhileBoardingAndCustomerIsNotified() {
        currentIs(ServiceStatus.BOARDING);
        DiaryUpdate saved = service.post("b1", photo, "  กินข้าวเก่งมาก  ");
        assertThat(saved.getBookingId()).isEqualTo("b1");
        assertThat(saved.getMediaUrl()).isEqualTo("/api/media/dog.png");
        assertThat(saved.getCaption()).isEqualTo("กินข้าวเก่งมาก");
        verify(chat).postSystemMessage("b1", MessageType.IMAGE, "มีไดอารี่ใหม่: กินข้าวเก่งมาก", "/api/media/dog.png");
    }

    @Test
    void cannotPostAfterServiceIsCompleted() {
        currentIs(ServiceStatus.COMPLETED);
        assertThatThrownBy(() -> service.post("b1", photo, "ส่งกลับบ้านแล้ว"))
                .isInstanceOf(ResponseStatusException.class);
        verify(diaries, never()).save(any());
        verifyNoInteractions(chat);
    }

    @Test
    void postNeedsPhotoOrCaption() {
        currentIs(ServiceStatus.BATHING);
        assertThatThrownBy(() -> service.post("b1", null, "   "))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("กรุณาแนบรูป/วิดีโอ");
        verify(diaries, never()).save(any());
    }
}
