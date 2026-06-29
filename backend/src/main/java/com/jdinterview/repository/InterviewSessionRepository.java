package com.jdinterview.repository;

import com.jdinterview.model.InterviewSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, Long> {
    List<InterviewSession> findTop20ByOrderByCreatedAtDesc();
}
