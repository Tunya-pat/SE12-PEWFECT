package com.example.project.domain.policy;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PlatformFeePolicyRepository extends MongoRepository<PlatformFeePolicy, String> {
    List<PlatformFeePolicy> findAllByOrderByEffectiveDateDescCreatedAtDesc();
}
