package com.example.project.admin.platform.repository;

import com.example.project.admin.platform.model.Announcement;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AnnouncementRepository extends MongoRepository<Announcement, String> {}
