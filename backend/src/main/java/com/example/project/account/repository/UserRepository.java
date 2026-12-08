package com.example.project.account.repository;

import com.example.project.account.model.User;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByAuthProviderAndProviderUserId(String authProvider, String providerUserId);
}
