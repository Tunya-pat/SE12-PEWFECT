package com.example.project.chat;

import java.time.Instant;

/** 1 แถวในกล่องแชทรวม (ไม่ใช่ตารางใน DB สร้างจาก Chat_Room + Chat_Message + ชื่อจากตาราง placeholder) */
public record ChatInboxItem(
        String roomId,
        String bookingId,
        ChatRoomStatus status,
        Instant chatExpiresAt,
        String title,
        String subtitle,
        String lastMessage,
        SenderType lastSenderType,
        boolean lastFromMe,
        Instant lastMessageAt,
        long unreadCount) {

    Instant sortTime() { return lastMessageAt; }
}
