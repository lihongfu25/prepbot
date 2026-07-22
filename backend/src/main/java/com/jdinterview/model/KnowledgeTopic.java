package com.jdinterview.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.util.UUID;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "knowledge_topic")
public class KnowledgeTopic {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;

    /** Ưu tiên cao | Trung bình | Bổ sung */
    private String priority;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "jd_id")
    @JsonIgnore
    private JobDescription jd;

    @OneToMany(mappedBy = "topic", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<KnowledgeConcept> concepts = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public JobDescription getJd() { return jd; }
    public void setJd(JobDescription jd) { this.jd = jd; }
    public List<KnowledgeConcept> getConcepts() { return concepts; }
    public void setConcepts(List<KnowledgeConcept> c) { this.concepts = c; }
}
