package com.jdinterview.repository;

import com.jdinterview.model.KnowledgeConcept;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface KnowledgeConceptRepository extends JpaRepository<KnowledgeConcept, UUID> {
}
