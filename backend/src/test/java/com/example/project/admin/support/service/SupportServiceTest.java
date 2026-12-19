package com.example.project.admin.support.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.project.account.model.User;
import com.example.project.admin.audit.model.AuditLog;
import com.example.project.admin.support.dto.SupportDtos.Faq;
import com.example.project.admin.support.dto.SupportDtos.FaqInput;
import com.example.project.admin.support.dto.SupportDtos.MessageInput;
import com.example.project.admin.support.dto.SupportDtos.TicketUpdate;
import com.example.project.admin.support.model.FAQArticle;
import com.example.project.admin.support.model.SupportTicket;
import com.example.project.admin.support.model.TicketMessage;
import com.example.project.admin.support.repository.FAQArticleRepository;
import com.example.project.admin.support.repository.SupportTicketRepository;
import com.example.project.admin.support.repository.TicketMessageRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SupportServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-07T03:00:00Z");
    private static final String TICKET = "ticket-1";
    private final SupportTicketRepository tickets = mock(SupportTicketRepository.class);
    private final TicketMessageRepository messages = mock(TicketMessageRepository.class);
    private final FAQArticleRepository faqs = mock(FAQArticleRepository.class);
    private final MongoTemplate mongo = mock(MongoTemplate.class);
    private final TicketUpdates updates = mock(TicketUpdates.class);
    private final SupportService support = new SupportService(tickets, messages, faqs, mongo, updates);
    private final User customer = user("customer-1", "customer");
    private final User staff = user("staff-1", "SUPPORT_STAFF");

    // Admin TC-08 (U4) เผยแพร่ FAQ ใหม่และบันทึกผู้ดำเนินการใน Audit Log
    @Test
    void tc08_publishFaqStoresArticleAndAuditLog() {
        when(faqs.insert(any(FAQArticle.class))).thenAnswer(call -> {
            FAQArticle row = call.getArgument(0);
            return new FAQArticle("faq-1", row.category(), row.question(), row.answer(), row.status(),
                    row.updatedBy(), row.publishedAt());
        });

        var result = support.publishFaq(null, new FaqInput(" How to book? ", " Open booking. ", " Booking "), staff);

        assertThat(result).isEqualTo(new Faq("faq-1", "How to book?", "Open booking.", "Booking", "PUBLISHED"));
        var audit = ArgumentCaptor.forClass(AuditLog.class);
        verify(mongo).insert(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("CREATE");
        assertThat(audit.getValue().targetId()).isEqualTo(result.id());
        assertThat(audit.getValue().actorId()).isEqualTo(staff.id());
    }

    // Admin TC-09 (U6) เจ้าหน้าที่ตอบกลับ Ticket และเก็บข้อความตามบัญชีผู้ส่ง
    @Test
    void tc09_staffReplyPersistsPublicMessageAndNotifiesOwner() {
        when(tickets.findById(TICKET)).thenReturn(Optional.of(ticket("OPEN", "NORMAL", null)));
        when(messages.insert(any(TicketMessage.class))).thenAnswer(call -> call.getArgument(0));

        var result = support.send(TICKET, staff, true, new MessageInput(" We are checking. ", false));

        assertThat(result.text()).isEqualTo("We are checking.");
        assertThat(result.internal()).isFalse();
        var stored = ArgumentCaptor.forClass(TicketMessage.class);
        verify(messages).insert(stored.capture());
        assertThat(stored.getValue().senderId()).isEqualTo(staff.id());
        assertThat(stored.getValue().ticketId()).isEqualTo(TICKET);
        verify(updates).changed(customer.id(), false);
    }

    // Admin TC-10 (U6) ลูกค้าคนอื่นเปิดข้อความของ Ticket ไม่ได้
    @Test
    void tc10_otherCustomerCannotReadTicketMessages() {
        when(tickets.findById(TICKET)).thenReturn(Optional.of(ticket("OPEN", "NORMAL", null)));

        assertThat(assertThrows(ResponseStatusException.class,
                () -> support.messages(TICKET, user("customer-2", "customer"), false)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(mongo, messages, updates);
    }

    // Admin TC-11 (U12) เจ้าหน้าที่รับงานและเปลี่ยนสถานะและความสำคัญได้
    @Test
    void tc11_assigningTicketPersistsAssigneePriorityAndStatus() {
        var update = ArgumentCaptor.forClass(Update.class);
        when(mongo.findAndModify(any(), any(), any(FindAndModifyOptions.class), eq(SupportTicket.class)))
                .thenReturn(ticket("IN_PROGRESS", "HIGH", staff.id()));

        var result = support.updateTicket(TICKET, staff, new TicketUpdate("IN_PROGRESS", "HIGH", true));

        verify(mongo).findAndModify(any(), update.capture(), any(FindAndModifyOptions.class), eq(SupportTicket.class));
        assertThat(update.getValue().getUpdateObject().get("$set", Document.class))
                .containsEntry("assignedTo", staff.id()).containsEntry("status", "IN_PROGRESS").containsEntry("priority", "HIGH");
        assertThat(result.assigned()).isTrue();
        verify(updates).changed(customer.id(), false);
    }

    private SupportTicket ticket(String status, String priority, String assignee) {
        return new SupportTicket(TICKET, customer.id(), assignee, "Booking issue", "Please check",
                "B1", "Booking", priority, status, NOW, NOW);
    }

    private static User user(String id, String role) {
        return new User(id, id + "@example.com", "", "test-hash", id, "", List.of(role), "ACTIVE",
                "LOCAL", null, null, null, NOW, NOW);
    }
}
