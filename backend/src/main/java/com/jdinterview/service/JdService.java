package com.jdinterview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jdinterview.dto.Dtos.*;
import com.jdinterview.model.Cv;
import com.jdinterview.model.JobDescription;
import com.jdinterview.model.KnowledgeConcept;
import com.jdinterview.model.KnowledgeTopic;
import com.jdinterview.repository.JobDescriptionRepository;
import com.jdinterview.repository.KnowledgeConceptRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class JdService {

    static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault());

    private final JobDescriptionRepository jdRepo;
    private final KnowledgeConceptRepository conceptRepo;
    private final GeminiService gemini;
    private final CvService cvService;
    private final SessionService sessionService;
    private final ObjectMapper mapper = new ObjectMapper();

    public JdService(JobDescriptionRepository jdRepo, KnowledgeConceptRepository conceptRepo,
                     GeminiService gemini, CvService cvService, SessionService sessionService) {
        this.jdRepo = jdRepo;
        this.conceptRepo = conceptRepo;
        this.gemini = gemini;
        this.cvService = cvService;
        this.sessionService = sessionService;
    }

    @Transactional
    public JdView create(JdCreateRequest req, UUID userId) {
        JobDescription jd = new JobDescription();
        jd.setOwnerId(userId);
        jd.setBody(req.body());
        jd.setTitle(blankTo(req.title(), "Vị trí mới"));
        jd.setCompany(blankTo(req.company(), ""));
        jd.setRole(blankTo(req.title(), "")); // dùng title làm role khi phân tích
        jd.setLevel(blankTo(req.level(), "Middle"));
        jd.setStatus("new");

        // AI phân tích -> skills + topics + concepts
        JsonNode a = gemini.analyzeJdForStorage(req.body(), jd.getRole(), jd.getLevel());
        jd.setSummary(a.path("summary").asText(""));

        List<String> skills = new ArrayList<>();
        a.path("skills").forEach(s -> skills.add(s.asText("")));
        jd.setSkills(skills);

        for (JsonNode t : a.path("topics")) {
            KnowledgeTopic topic = new KnowledgeTopic();
            topic.setName(t.path("name").asText(""));
            topic.setPriority(normPriority(t.path("priority").asText("")));
            topic.setJd(jd);
            for (JsonNode c : t.path("concepts")) {
                KnowledgeConcept concept = new KnowledgeConcept();
                concept.setTitle(c.path("title").asText(""));
                concept.setWhy(c.path("why").asText(""));
                concept.setCore(c.path("core").asText(""));
                concept.setDone(false);
                concept.setTopic(topic);
                topic.getConcepts().add(concept);
            }
            jd.getTopics().add(topic);
        }
        JobDescription saved = jdRepo.save(jd);
        // Tạo sẵn phòng phỏng vấn (session pending) cho JD -> hiện ngay ở tab Phỏng vấn.
        sessionService.createRoom(saved, userId);
        return toView(saved);
    }

    @Transactional(readOnly = true)
    public List<JdView> list(UUID userId) {
        List<JdView> out = new ArrayList<>();
        for (JobDescription jd : jdRepo.findByOwnerIdOrderByCreatedAtDesc(userId)) out.add(toView(jd));
        return out;
    }

    /** Đọc file JD (PDF/ảnh) -> tự map role/level/company/body để prefill form. */
    public JdExtract extractFields(byte[] file, String mimeType) {
        return gemini.extractJdFields(file, mimeType);
    }

    @Transactional(readOnly = true)
    public JdDetail getDetail(UUID id, UUID userId) {
        JobDescription jd = ownedJd(id, userId);
        return new JdDetail(jd.getId(), jd.getTitle(), jd.getCompany(), jd.getRole(), jd.getLevel(), jd.getBody(),
                jd.getMatchFitScore(), jsonToList(jd.getMatchMatched()), jsonToList(jd.getMatchMissing()),
                jd.getMatchSuggestion(), jd.getMatchedAt() == null ? null : DATE_FMT.format(jd.getMatchedAt()));
    }

    /** Kiểm tra độ phù hợp CV (của user) <-> JD, lưu kết quả vào JD. */
    @Transactional
    public MatchResult match(UUID jdId, UUID userId) {
        JobDescription jd = ownedJd(jdId, userId);
        Cv cv = cvService.currentEntity(userId);
        if (cv == null)
            throw new IllegalArgumentException("Bạn chưa upload CV. Hãy upload CV trước khi kiểm tra độ phù hợp.");

        JsonNode m = gemini.matchCvJdRaw(cv.getRawText(), cv.getSkills(), jd.getBody());
        int fit = Math.max(0, Math.min(100, m.path("fitScore").asInt(0)));
        List<String> matched = toStringList(m.path("matched"));
        List<String> missing = toStringList(m.path("missing"));
        String suggestion = m.path("suggestion").asText("");

        jd.setMatchFitScore(fit);
        jd.setMatchMatched(listToJson(matched));
        jd.setMatchMissing(listToJson(missing));
        jd.setMatchSuggestion(suggestion);
        jd.setMatchedAt(Instant.now());
        jdRepo.save(jd);

        return new MatchResult(fit, matched, missing, suggestion);
    }

    private String listToJson(List<String> l) {
        try { return mapper.writeValueAsString(l); } catch (Exception e) { return "[]"; }
    }
    private List<String> jsonToList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return mapper.readValue(json, mapper.getTypeFactory().constructCollectionType(List.class, String.class)); }
        catch (Exception e) { return new ArrayList<>(); }
    }
    private static List<String> toStringList(JsonNode arr) {
        List<String> out = new ArrayList<>();
        if (arr != null && arr.isArray()) arr.forEach(n -> out.add(n.asText("")));
        return out;
    }

    /** Kiến thức của MỘT JD (gắn đúng theo quan hệ Topic -> JD). */
    @Transactional(readOnly = true)
    public List<TopicView> knowledgeForJd(UUID jdId, UUID userId) {
        JobDescription jd = ownedJd(jdId, userId);
        List<TopicView> out = new ArrayList<>();
        for (KnowledgeTopic t : jd.getTopics()) {
            List<ConceptView> items = new ArrayList<>();
            for (KnowledgeConcept c : t.getConcepts())
                items.add(new ConceptView(c.getId(), c.getTitle(), c.getWhy(), c.getCore(), c.isDone()));
            out.add(new TopicView(t.getId(), t.getName(), t.getPriority(), items));
        }
        return out;
    }

    /** Tổng số khái niệm chưa ôn (các JD của user) — cho Dashboard. */
    @Transactional(readOnly = true)
    public int conceptsToReviewCount(UUID userId) {
        int n = 0;
        for (JobDescription jd : jdRepo.findByOwnerIdOrderByCreatedAtDesc(userId))
            for (KnowledgeTopic t : jd.getTopics())
                for (KnowledgeConcept c : t.getConcepts())
                    if (!c.isDone()) n++;
        return n;
    }

    @Transactional
    public void toggleConcept(UUID conceptId, UUID userId) {
        KnowledgeConcept c = conceptRepo.findById(conceptId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy concept " + conceptId));
        // chỉ chủ sở hữu JD chứa concept này mới được tick
        JobDescription jd = c.getTopic() == null ? null : c.getTopic().getJd();
        if (jd == null || !userId.equals(jd.getOwnerId()))
            throw new IllegalArgumentException("Không có quyền với mục kiến thức này.");
        c.setDone(!c.isDone());
        conceptRepo.save(c);
    }

    /* ===================== helpers ===================== */

    /** Lấy JD và đảm bảo thuộc về user; nếu không -> báo không tìm thấy (tránh lộ dữ liệu người khác). */
    private JobDescription ownedJd(UUID id, UUID userId) {
        JobDescription jd = jdRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy JD."));
        if (userId == null || !userId.equals(jd.getOwnerId()))
            throw new IllegalArgumentException("Không tìm thấy JD.");
        return jd;
    }

    JdView toView(JobDescription jd) {
        return new JdView(jd.getId(), jd.getTitle(), jd.getCompany(), jd.getLevel(),
                jd.getSkills(), DATE_FMT.format(jd.getCreatedAt()), jd.getStatus());
    }

    JobDescription entity(UUID id) {
        return jdRepo.findById(id).orElse(null);
    }

    JobDescriptionRepository repo() { return jdRepo; }

    private static String blankTo(String s, String def) {
        return (s == null || s.isBlank()) ? def : s.trim();
    }

    private static String normPriority(String p) {
        if (p == null) return "Trung bình";
        String x = p.trim();
        if (x.equalsIgnoreCase("Ưu tiên cao") || x.equalsIgnoreCase("Bổ sung") || x.equalsIgnoreCase("Trung bình"))
            return x;
        return "Trung bình";
    }
}
