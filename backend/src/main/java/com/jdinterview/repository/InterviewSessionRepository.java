package com.jdinterview.repository;

import com.jdinterview.model.InterviewSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, UUID> {
    List<InterviewSession> findTop20ByOwnerIdOrderByCreatedAtDesc(UUID ownerId);
    long countByOwnerId(UUID ownerId);

    /** "Phòng" của 1 JD cho 1 user (mỗi JD tạo sẵn 1 session pending khi thêm JD). */
    Optional<InterviewSession> findFirstByOwnerIdAndJdIdOrderByCreatedAtDesc(UUID ownerId, UUID jdId);
}
