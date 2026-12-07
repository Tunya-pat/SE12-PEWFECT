package com.example.project.admin.moderation.repository;

import com.example.project.admin.moderation.model.AccountRestriction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AccountRestrictionRepository extends MongoRepository<AccountRestriction, String> {
    Page<AccountRestriction> findByTargetTypeAndTargetId(String targetType, String targetId, Pageable pageable);
}
