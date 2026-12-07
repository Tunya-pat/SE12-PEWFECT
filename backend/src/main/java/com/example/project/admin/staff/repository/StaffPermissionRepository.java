package com.example.project.admin.staff.repository;

import com.example.project.admin.staff.model.StaffPermission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface StaffPermissionRepository extends MongoRepository<StaffPermission, String> {
    Page<StaffPermission> findByStaffId(String staffId, Pageable pageable);
}
