package com.jdinterview.repository;

import com.jdinterview.model.JobDescription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JobDescriptionRepository extends JpaRepository<JobDescription, UUID> {
    List<JobDescription> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
    long countByOwnerId(UUID ownerId);
}
