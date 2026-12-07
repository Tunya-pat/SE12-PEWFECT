package com.example.project.admin.support.dto;

import com.example.project.admin.support.model.FAQArticle;
import com.example.project.admin.support.model.SupportTicket;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class SupportDtos {
    private SupportDtos() {}

    public record TicketInput(@NotBlank @Size(max = 160) String subject,
                              @NotBlank @Size(max = 4_000) String description,
                              @NotBlank @Size(max = 120) String category,
                              @Size(max = 80) String bookingId) {}

    public record MessageInput(@NotBlank @Size(max = 4_000) String text, boolean internal) {}

    public record TicketUpdate(@NotBlank @Pattern(regexp = "OPEN|IN_PROGRESS|RESOLVED") String status,
                               @NotBlank @Pattern(regexp = "NORMAL|HIGH") String priority,
                               boolean assignToMe) {}

    public record FaqInput(@NotBlank @Size(max = 160) String question,
                           @NotBlank @Size(max = 4_000) String answer,
                           @NotBlank @Size(max = 120) String category) {}

    public record Ticket(String id, String subject, String description, String bookingId, String category,
                         String priority, String status, boolean assigned, Instant updatedAt) {
        public static Ticket from(SupportTicket ticket) {
            return new Ticket(ticket.id(), ticket.subject(), ticket.description(), ticket.bookingId(), ticket.category(),
                    ticket.priority(), ticket.status(), ticket.assignedTo() != null && !ticket.assignedTo().isBlank(), ticket.updatedAt());
        }
    }

    public record Message(String id, String text, boolean own, boolean internal, Instant sentAt) {}

    public record Faq(String id, String question, String answer, String category, String status) {
        public static Faq from(FAQArticle faq) {
            return new Faq(faq.id(), faq.question(), faq.answer(), faq.category(), faq.status());
        }
    }
}
