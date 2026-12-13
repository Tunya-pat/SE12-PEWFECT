package com.example.project.admin.moderation.service;

import com.example.project.account.model.User;
import com.example.project.account.repository.UserRepository;
import com.example.project.account.service.AccountAccess;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
public class UserModerationService {
    private final UserRepository users;
    private final MongoTemplate mongo;

    public UserModerationService(UserRepository users, MongoTemplate mongo) {
        this.users = users;
        this.mongo = mongo;
    }

    public record AccountRow(String id, String name, String email, String phone, String role, String status, String reason) {
        static AccountRow from(User user) {
            return new AccountRow(user.id(), user.fullName(), user.email(), user.phone(), AccountAccess.role(user),
                    user.status(), user.restrictionReason());
        }
    }

    public List<AccountRow> list() {
        return users.findAll(PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .map(AccountRow::from).getContent();
    }

    public AccountRow changeStatus(String id, String status, String reason, User actor) {
        User user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบบัญชี"));
        if (AccountAccess.role(user).equals("admin") || !("ACTIVE".equalsIgnoreCase(user.status()) || "SUSPENDED".equalsIgnoreCase(user.status()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "บัญชีนี้เปลี่ยนสถานะจากเมนูนี้ไม่ได้");
        }
        Query query = Query.query(Criteria.where("id").is(id).and("status").is(user.status()).and("roles").is(user.roles()));
        Update update = new Update().set("status", status).set("restrictionReason", reason.trim())
                .set("authVersion", UUID.randomUUID().toString()).set("updatedAt", Instant.now());
        User saved = mongo.findAndModify(query, update, FindAndModifyOptions.options().returnNew(true), User.class);
        if (saved == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "สถานะบัญชีเปลี่ยนไปแล้ว กรุณาโหลดข้อมูลใหม่");
        mongo.insert(new com.example.project.admin.audit.model.AuditLog(null, actor.id(),
                "ACCOUNT_" + status, "USER", id, new org.bson.Document("actorName", actor.fullName())
                        .append("reason", reason.trim()), Instant.now()));
        return AccountRow.from(saved);
    }
}
