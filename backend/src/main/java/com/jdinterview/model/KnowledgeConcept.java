package com.jdinterview.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(name = "knowledge_concept")
public class KnowledgeConcept {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(columnDefinition = "text")
    private String title;

    @Column(columnDefinition = "text")
    private String why;

    /** Kiến thức cốt lõi cần nắm của khái niệm này (AI sinh). */
    @Column(columnDefinition = "text")
    private String core;

    private boolean done = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id")
    @JsonIgnore
    private KnowledgeTopic topic;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getWhy() { return why; }
    public void setWhy(String why) { this.why = why; }
    public String getCore() { return core; }
    public void setCore(String core) { this.core = core; }
    public boolean isDone() { return done; }
    public void setDone(boolean done) { this.done = done; }
    public KnowledgeTopic getTopic() { return topic; }
    public void setTopic(KnowledgeTopic topic) { this.topic = topic; }
}
