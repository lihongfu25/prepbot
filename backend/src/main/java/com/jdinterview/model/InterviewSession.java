package com.jdinterview.model;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "interview_session")
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String role;
    private String level;
    private String interviewType;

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
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getInterviewType() { return interviewType; }
    public void setInterviewType(String t) { this.interviewType = t; }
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
