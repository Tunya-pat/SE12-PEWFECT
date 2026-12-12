package com.example.project.chat;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Chat_Message — ข้อความในห้องแชท (ถูกลบเมื่อปิดห้อง) */
@Document(collection = "chat_messages")
public class ChatMessage {
    @Id
    private String id;               // message_id
    @Indexed
    private String roomId;           // FK → chat_rooms
    private String senderId;         // FK → users (PLACEHOLDER) / null เมื่อเป็นข้อความระบบ
    private SenderType senderType;
    private MessageType messageType;
    private String content;
    private String mediaUrl;
    private boolean isRead;
    private Instant createdAt;

    public ChatMessage() {}

    public ChatMessage(String roomId, String senderId, SenderType senderType, MessageType messageType,
                       String content, String mediaUrl, Instant createdAt) {
        this.roomId = roomId;
        this.senderId = senderId;
        this.senderType = senderType;
        this.messageType = messageType;
        this.content = content;
        this.mediaUrl = mediaUrl;
        this.createdAt = createdAt;
    }

    /** ถอนรูป/วิดีโอออกจากข้อความ (เช่น ร้านลบโพสต์ไดอารี่ที่ลงผิด) เหลือเป็นข้อความแจ้งแทน */
    public void retractMedia(String note) {
        this.messageType = MessageType.TEXT;
        this.mediaUrl = null;
        this.content = note;
    }

    public String getId() { return id; }
    public String getRoomId() { return roomId; }
    public String getSenderId() { return senderId; }
    public SenderType getSenderType() { return senderType; }
    public MessageType getMessageType() { return messageType; }
    public String getContent() { return content; }
    public String getMediaUrl() { return mediaUrl; }
    public boolean getIsRead() { return isRead; }
    public Instant getCreatedAt() { return createdAt; }

    void markRead() { this.isRead = true; }
}
