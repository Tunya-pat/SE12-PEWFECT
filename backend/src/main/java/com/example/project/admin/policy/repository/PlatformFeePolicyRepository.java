package com.example.project.admin.policy.repository;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.example.project.admin.policy.model.PlatformFeePolicy;

public interface PlatformFeePolicyRepository extends MongoRepository<PlatformFeePolicy, String> {
    List<PlatformFeePolicy> findAllByOrderByEffectiveDateDescCreatedAtDesc();
}
