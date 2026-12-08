package com.example.project.admin.support.service;

import com.example.project.account.model.User;
import com.example.project.admin.support.dto.SupportDtos.*;
import com.example.project.admin.support.model.FAQArticle;
import com.example.project.admin.support.model.SupportTicket;
import com.example.project.admin.support.model.TicketMessage;
import com.example.project.admin.support.repository.FAQArticleRepository;
import com.example.project.admin.support.repository.SupportTicketRepository;
import com.example.project.admin.support.repository.TicketMessageRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SupportService {
    private static final String PUBLISHED = "PUBLISHED";
    private final SupportTicketRepository tickets;
    private final TicketMessageRepository messages;
    private final FAQArticleRepository faqs;
    private final MongoTemplate mongo;

    public SupportService(SupportTicketRepository tickets, TicketMessageRepository messages,
                          FAQArticleRepository faqs, MongoTemplate mongo) {
        this.tickets = tickets;
        this.messages = messages;
        this.faqs = faqs;
        this.mongo = mongo;
    }

    public List<Ticket> tickets(User user, boolean admin) {
        var page = PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        return (admin ? tickets.findAll(page) : tickets.findByCreatedBy(user.id(), page))
                .map(Ticket::from).getContent();
    }

    public Ticket create(User user, TicketInput input) {
        Instant now = Instant.now();
        String bookingId = input.bookingId() == null ? null : input.bookingId().trim();
        return Ticket.from(tickets.insert(new SupportTicket(null, user.id(), null, input.subject().trim(),
                input.description().trim(), bookingId, input.category().trim(), "NORMAL", "OPEN", now, now)));
    }

    public List<Message> messages(String id, User user, boolean admin) {
        SupportTicket ticket = requireTicket(id, user, admin);
        List<Message> result = new ArrayList<>();
        String initial = ticket.description();
        if (ticket.bookingId() != null && !ticket.bookingId().isBlank()) initial += " · " + ticket.bookingId();
        result.add(new Message(id + "-initial", initial, Objects.equals(ticket.createdBy(), user.id()), false, ticket.createdAt()));
        Criteria query = Criteria.where("ticketId").is(id);
        if (!admin) query.and("internal").ne(true);
        List<TicketMessage> recent = mongo.find(Query.query(query).with(Sort.by(Sort.Direction.DESC, "sentAt", "id")).limit(200), TicketMessage.class);
        for (int i = recent.size() - 1; i >= 0; i--) result.add(toMessage(recent.get(i), user));
        return result;
    }

    public Message send(String id, User user, boolean admin, MessageInput input) {
        SupportTicket ticket = requireTicket(id, user, admin);
        if (!admin && input.internal()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!input.internal() && "RESOLVED".equalsIgnoreCase(ticket.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ticket นี้ปิดแล้ว");
        }
        Instant now = Instant.now();
        mongo.updateFirst(Query.query(Criteria.where("id").is(id)), new Update().set("updatedAt", now), SupportTicket.class);
        return toMessage(messages.insert(new TicketMessage(null, id, user.id(), input.text().trim(), List.of(), now, input.internal())), user);
    }

    public Ticket updateTicket(String id, User admin, TicketUpdate input) {
        Update update = new Update().set("status", input.status()).set("priority", input.priority()).set("updatedAt", Instant.now());
        if (input.assignToMe()) update.set("assignedTo", admin.id());
        SupportTicket ticket = mongo.findAndModify(Query.query(Criteria.where("id").is(id)), update,
                FindAndModifyOptions.options().returnNew(true), SupportTicket.class);
        if (ticket == null) throw notFound();
        return Ticket.from(ticket);
    }

    public List<Faq> faqs(boolean admin) {
        Sort sort = Sort.by(Sort.Direction.DESC, "publishedAt");
        return (admin ? faqs.findAll(sort) : faqs.findByStatusIgnoreCase(PUBLISHED, sort)).stream().map(Faq::from).toList();
    }

    public Faq publishFaq(String id, FaqInput input, User admin) {
        if (id != null && !faqs.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ FAQ");
        FAQArticle article = new FAQArticle(id, input.category().trim(), input.question().trim(), input.answer().trim(),
                PUBLISHED, admin.id(), Instant.now());
        return Faq.from(id == null ? faqs.insert(article) : faqs.save(article));
    }

    private SupportTicket requireTicket(String id, User user, boolean admin) {
        return tickets.findById(id).filter(ticket -> admin || Objects.equals(ticket.createdBy(), user.id())).orElseThrow(this::notFound);
    }

    private Message toMessage(TicketMessage message, User user) {
        return new Message(message.id(), message.message(), Objects.equals(message.senderId(), user.id()),
                Boolean.TRUE.equals(message.internal()), message.sentAt());
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ Ticket");
    }
}
