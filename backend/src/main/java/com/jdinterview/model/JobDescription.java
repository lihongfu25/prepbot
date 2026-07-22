package com.jdinterview.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "job_description", indexes = @Index(columnList = "ownerId"))
public class JobDescription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID ownerId;   // chủ sở hữu (id user đăng nhập)

    private String title;
    private String company;
    private String role;
    private String level;

    @Column(columnDefinition = "text")
    private String body;

    @Column(columnDefinition = "text")
    private String summary;

    /** ready | interviewed | new */
    private String status = "new";

    // ----- Kết quả kiểm tra độ phù hợp CV <-> JD (null = chưa kiểm tra) -----
    private Integer matchFitScore;
    @Column(columnDefinition = "text")
    private String matchMatched;    // JSON array<string>
    @Column(columnDefinition = "text")
    private String matchMissing;    // JSON array<string>
    @Column(columnDefinition = "text")
    private String matchSuggestion;
    private java.time.Instant matchedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "jd_skill", joinColumns = @JoinColumn(name = "jd_id"))
    @Column(name = "skill")
    private List<String> skills = new ArrayList<>();

    private Instant createdAt = Instant.now();

    // LAZY để tránh MultipleBagFetchException (đã có skills là EAGER bag).
    // Chỉ được đọc trong @Transactional (JdService.knowledge / DashboardService).
    @OneToMany(mappedBy = "jd", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<KnowledgeTopic> topics = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOwnerId() { return ownerId; }
    public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getMatchFitScore() { return matchFitScore; }
    public void setMatchFitScore(Integer v) { this.matchFitScore = v; }
    public String getMatchMatched() { return matchMatched; }
    public void setMatchMatched(String v) { this.matchMatched = v; }
    public String getMatchMissing() { return matchMissing; }
    public void setMatchMissing(String v) { this.matchMissing = v; }
    public String getMatchSuggestion() { return matchSuggestion; }
    public void setMatchSuggestion(String v) { this.matchSuggestion = v; }
    public java.time.Instant getMatchedAt() { return matchedAt; }
    public void setMatchedAt(java.time.Instant t) { this.matchedAt = t; }
    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant t) { this.createdAt = t; }
    public List<KnowledgeTopic> getTopics() { return topics; }
    public void setTopics(List<KnowledgeTopic> topics) { this.topics = topics; }
}
