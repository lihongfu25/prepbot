package com.jdinterview.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "qa_record")
public class QaRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private int idx;

    @Column(columnDefinition = "text")
    private String question;
    @Column(columnDefinition = "text")
    private String answer;

    private int score;
    @Column(columnDefinition = "text")
    private String feedback;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    @JsonIgnore
    private InterviewSession session;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public int getIdx() { return idx; }
    public void setIdx(int idx) { this.idx = idx; }
    public String getQuestion() { return question; }
    public void setQuestion(String q) { this.question = q; }
    public String getAnswer() { return answer; }
    public void setAnswer(String a) { this.answer = a; }
    public int getScore() { return score; }
    public void setScore(int s) { this.score = s; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String f) { this.feedback = f; }
    public InterviewSession getSession() { return session; }
    public void setSession(InterviewSession s) { this.session = s; }
}
