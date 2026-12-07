package com.example.project.admin.support.model;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "faq_articles")
public record FAQArticle(
        @Id String id,
        String category,
        String question,
        String answer,
        String status,
        String updatedBy,
        Instant publishedAt
) {}
