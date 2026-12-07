package com.example.project.admin.support.repository;

import com.example.project.admin.support.model.FAQArticle;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FAQArticleRepository extends MongoRepository<FAQArticle, String> {
    List<FAQArticle> findByStatusIgnoreCase(String status, Sort sort);
}
