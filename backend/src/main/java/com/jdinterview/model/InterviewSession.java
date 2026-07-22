package com.jdinterview.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "interview_session", indexes = @Index(columnList = "ownerId"))
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID ownerId;   // chủ sở hữu (id user đăng nhập)

    private String role;
    private String level;
    private String interviewType;

    private UUID jdId;              // liên kết JD (nếu bắt đầu từ danh sách JD)
    private String title;          // tên vị trí hiển thị
    private String company;
    private Integer durationMin;
    private Integer questionCount;
    private String status = "done"; // done | pending

    private int overall;            // điểm trung bình có trọng số
    private int scoreTechnical;
    private int scoreProblem;
    private int scoreCommunication;
    private int scoreExperience;

    @Column(columnDefinition = "text")
    private String overallComment;

    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<QaRecord> answers = new ArrayList<>();

    // getters / setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOwnerId() { return ownerId; }
    public void setOwnerId(UUID ownerId) { this.ownerId = ownerId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getInterviewType() { return interviewType; }
    public void setInterviewType(String t) { this.interviewType = t; }
    public UUID getJdId() { return jdId; }
    public void setJdId(UUID jdId) { this.jdId = jdId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public Integer getDurationMin() { return durationMin; }
    public void setDurationMin(Integer d) { this.durationMin = d; }
    public Integer getQuestionCount() { return questionCount; }
    public void setQuestionCount(Integer q) { this.questionCount = q; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public int getOverall() { return overall; }
    public void setOverall(int overall) { this.overall = overall; }
    public int getScoreTechnical() { return scoreTechnical; }
    public void setScoreTechnical(int v) { this.scoreTechnical = v; }
    public int getScoreProblem() { return scoreProblem; }
    public void setScoreProblem(int v) { this.scoreProblem = v; }
    public int getScoreCommunication() { return scoreCommunication; }
    public void setScoreCommunication(int v) { this.scoreCommunication = v; }
    public int getScoreExperience() { return scoreExperience; }
    public void setScoreExperience(int v) { this.scoreExperience = v; }
    public String getOverallComment() { return overallComment; }
    public void setOverallComment(String c) { this.overallComment = c; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant t) { this.createdAt = t; }
    public List<QaRecord> getAnswers() { return answers; }
    public void setAnswers(List<QaRecord> a) { this.answers = a; }
}
