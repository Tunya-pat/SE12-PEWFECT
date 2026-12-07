package com.example.project.admin.platform.repository;

import com.example.project.admin.platform.model.PlatformSetting;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PlatformSettingRepository extends MongoRepository<PlatformSetting, String> {}
