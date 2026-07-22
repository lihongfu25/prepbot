package com.jdinterview.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** CV của user (dữ liệu cá nhân, gắn theo id user). */
@Entity
@Table(name = "cv", indexes = @Index(columnList = "userId"))
public class Cv {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID userId;

    private String fileName;

    @Column(columnDefinition = "text")
    private String summary;

    @Column(columnDefinition = "text")
    private String rawText;   // toàn văn CV để so khớp

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "cv_skill", joinColumns = @JoinColumn(name = "cv_id"))
    @Column(name = "skill")
    private List<String> skills = new ArrayList<>();

    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getFileName() { return fileName; }
    public void setFileName(String f) { this.fileName = f; }
    public String getSummary() { return summary; }
    public void setSummary(String s) { this.summary = s; }
    public String getRawText() { return rawText; }
    public void setRawText(String t) { this.rawText = t; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant t) { this.createdAt = t; }
}
