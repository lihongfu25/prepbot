package com.jdinterview.repository;

import com.jdinterview.model.Cv;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CvRepository extends JpaRepository<Cv, UUID> {
    Optional<Cv> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
}
