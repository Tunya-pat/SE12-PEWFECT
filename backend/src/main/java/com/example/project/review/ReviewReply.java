package com.example.project.review;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** ตาราง Review_Reply — คำตอบกลับรีวิวจากพนักงานร้าน (1 รีวิวตอบได้ 1 ครั้ง) */
@Document(collection = "review_replies")
public class ReviewReply {
    @Id
    private String id;              // reply_id
    @Indexed(unique = true)
    private String reviewId;        // FK → reviews
    private String staffId;         // FK → user พนักงานผู้ตอบ (PLACEHOLDER: demo_users)
    private String message;
    private Instant createdAt;
    private Instant editedAt;       // null = ยังไม่เคยแก้ไข

    public ReviewReply() {}

    public ReviewReply(String reviewId, String staffId, String message, Instant createdAt) {
        this.reviewId = reviewId;
        this.staffId = staffId;
        this.message = message;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getReviewId() { return reviewId; }
    public String getStaffId() { return staffId; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getEditedAt() { return editedAt; }

    public void edit(String message, Instant at) {
        this.message = message;
        this.editedAt = at;
    }
}
