package com.jdinterview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jdinterview.dto.Dtos.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bao bọc Gemini generateContent: phân tích JD, sinh câu hỏi/follow-up, chấm điểm.
 */
@Slf4j
@Service
public class GeminiService {

    private final WebClient http;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${app.gemini.api-key}")
    private String apiKey;
    @Value("${app.gemini.model}")
    private String model;
    @Value("${app.gemini.base-url}")
    private String baseUrl;

    public GeminiService(WebClient.Builder builder) {
        this.http = builder.build();
    }

    /* ===================== public API ===================== */

    public StudyPlan analyzeJd(AnalyzeRequest req) {
        String prompt = """
            Bạn là chuyên gia tuyển dụng. Phân tích JD sau cho vị trí "%s" cấp độ "%s", loại phỏng vấn "%s".
            Trả về JSON THUẦN đúng cấu trúc:
            {
             "summary": "1-2 câu tóm tắt vai trò & điều nhà tuyển dụng tìm kiếm",
             "topics": [{"name":"...", "why":"vì sao quan trọng", "points":["ý 1","ý 2","ý 3"]}],
             "commonQuestions": ["câu hỏi thường gặp 1", "..."],
             "resources": [{"title":"...", "url":"https://..."}]
            }
            Yêu cầu: 5-7 topics, 6-8 commonQuestions, 4-6 resources. Tiếng Việt. URL hợp lệ & thực tế.
            JD:
            \"\"\"%s\"\"\"
            """.formatted(nz(req.role()), nz(req.level()), nz(req.interviewType()), nz(req.jd()));

        JsonNode j = generateJson(prompt, analyzeSchema());
        List<Topic> topics = new ArrayList<>();
        for (JsonNode t : j.path("topics")) {
            topics.add(new Topic(t.path("name").asText(""), t.path("why").asText(""),
                    toStringList(t.path("points"))));
        }
        List<Resource> res = new ArrayList<>();
        for (JsonNode r : j.path("resources")) {
            res.add(new Resource(r.path("title").asText(""), r.path("url").asText("")));
        }
        return new StudyPlan(j.path("summary").asText(""), topics,
                toStringList(j.path("commonQuestions")), res);
    }

    public String nextQuestion(NextQuestionRequest req) {
        String convo = (req.history() == null ? List.<Turn>of() : req.history()).stream()
                .map(t -> ("ai".equalsIgnoreCase(t.role()) ? "INTERVIEWER" : "CANDIDATE") + ": " + t.text())
                .collect(Collectors.joining("\n"));

        String task = req.first()
                ? "Đây là câu hỏi MỞ ĐẦU. Chào ứng viên ngắn gọn (ví dụ: Chào bạn / Hi there) rồi đặt câu hỏi đầu tiên (giới thiệu bản thân / kinh nghiệm liên quan JD). TUYỆT ĐỐI KHÔNG sử dụng các placeholder (ví dụ: [Candidate Name], [Company Name])."
                : """
                  Lịch sử hội thoại:
                  %s
                  
                  Dựa trên câu trả lời GẦN NHẤT của ứng viên: nếu còn điểm đáng đào sâu/chưa rõ/nhắc tới điều thú vị → đặt câu hỏi FOLLOW-UP khai thác chính nội dung đó (nhắc lại chi tiết họ vừa nói để tăng tính chân thật). Nếu đã đủ rõ → chuyển sang chủ đề/kỹ năng mới theo JD.
                  """.formatted(convo);

        String prompt = """
            Bạn đóng vai NHÀ PHỎNG VẤN cho vị trí "%s" cấp "%s", loại "%s".
            Ngôn ngữ phỏng vấn: "%s"
            JD: \"\"\"%s\"\"\"
            %s
            Chỉ trả về DUY NHẤT 1 câu hỏi tiếp theo bằng đúng ngôn ngữ phỏng vấn được yêu cầu, nói chuyện trực tiếp với ứng viên như người thật, KHÔNG dùng các biến placeholder, ngắn gọn (1-3 câu), KHÔNG đánh số, KHÔNG giải thích thêm.
            """.formatted(nz(req.role()), nz(req.level()), nz(req.interviewType()), nz(req.lang()),
                          trim(req.jd(), 1500), task);

        return generateText(prompt).trim().replaceAll("^[\"']|[\"']$", "");
    }

    public JsonNode scoreRaw(ScoreRequest req) {
        StringBuilder qa = new StringBuilder();
        int i = 1;
        for (QaPair p : req.qa()) {
            qa.append("Câu ").append(i++).append(":\nHỎI: ").append(p.question())
              .append("\nTRẢ LỜI: ").append(p.answer()).append("\n\n");
        }
        String prompt = """
            Bạn là giám khảo phỏng vấn nghiêm túc, công bằng cho vị trí "%s" cấp "%s".
            Chấm theo 4 tiêu chí: "technical" (Kiến thức chuyên môn), "problem" (Giải quyết vấn đề), "communication" (Giao tiếp & trình bày), "experience" (Kinh nghiệm & ví dụ).
            Mỗi tiêu chí 0-100. Trả về JSON THUẦN:
            {
             "criteria":[{"key":"technical","score":0,"comment":"..."},{"key":"problem",...},{"key":"communication",...},{"key":"experience",...}],
             "perAnswer":[{"index":1,"score":0,"feedback":"điểm mạnh & cần cải thiện"}, ...],
             "overallComment":"3-4 câu tổng quan: điểm mạnh, điểm yếu, lời khuyên"
            }
            Chấm thực tế, không nương tay. Tiếng Việt.
            NỘI DUNG:
            %s
            """.formatted(nz(req.role()), nz(req.level()), qa);

        return generateJson(prompt, scoreSchema());
    }

    /**
     * Phân tích JD để LƯU: trả skills + topics (có priority) + concepts (title, why).
     * Dùng cho màn hình Danh sách JD và Tổng hợp kiến thức.
     */
    public JsonNode analyzeJdForStorage(String body, String role, String level) {
        String prompt = """
            Bạn là chuyên gia tuyển dụng. Phân tích JD sau (vị trí "%s", cấp "%s").
            Trả về JSON THUẦN:
            {
             "summary":"1-2 câu tóm tắt vai trò",
             "skills":["kỹ năng chính 1","..."],
             "topics":[{"name":"chủ đề","priority":"Ưu tiên cao|Trung bình|Bổ sung",
                        "concepts":[{"title":"khái niệm cần ôn","why":"vì sao quan trọng",
                                     "core":"kiến thức cốt lõi cần nắm của khái niệm này, 2-4 câu súc tích, có thể liệt kê ý chính"}]}]
            }
            Yêu cầu: 4-6 skills (ngắn gọn, dạng tag), 4-6 topics, mỗi topic 2-4 concepts.
            priority chỉ nhận đúng một trong ba giá trị: "Ưu tiên cao", "Trung bình", "Bổ sung".
            Tiếng Việt.
            JD:
            \"\"\"%s\"\"\"
            """.formatted(nz(role), nz(level), trim(body, 4000));
        return generateJson(prompt, jdStorageSchema());
    }

    /**
     * Đọc file JD (PDF/ảnh) và TỰ MAP các trường: role, level, company, body.
     * Dùng Gemini multimodal (inline_data) — không cần thư viện parse PDF.
     */
    public JdExtract extractJdFields(byte[] file, String mimeType) {
        if (file == null || file.length == 0)
            throw new IllegalArgumentException("File JD rỗng.");
        String base64 = java.util.Base64.getEncoder().encodeToString(file);
        String mt = (mimeType == null || mimeType.isBlank()) ? "application/pdf" : mimeType;

        List<Map<String, Object>> parts = List.of(
                Map.of("inline_data", Map.of("mime_type", mt, "data", base64)),
                Map.of("text", """
                    Đây là một mô tả công việc (JD). Trích xuất và trả về JSON THUẦN:
                    {
                     "role": "tên vị trí / chức danh",
                     "level": "cấp bậc, chỉ nhận một trong: Intern, Fresher, Junior, Middle, Senior, Lead (suy đoán nếu không ghi rõ)",
                     "company": "tên công ty (rỗng nếu không có)",
                     "body": "TOÀN VĂN nội dung JD ở dạng text thuần, giữ nguyên ngôn ngữ gốc, gộp các gạch đầu dòng lại"
                    }
                    Nếu không xác định được trường nào thì để chuỗi rỗng.
                    """)
        );
        JsonNode j = generateJsonParts(parts, jdExtractSchema());
        return new JdExtract(
                j.path("role").asText(""),
                normLevel(j.path("level").asText("")),
                j.path("company").asText(""),
                j.path("body").asText(""));
    }

    /** Đọc file CV (PDF/ảnh) -> {summary, skills[], text}. */
    public JsonNode extractCvRaw(byte[] file, String mimeType) {
        if (file == null || file.length == 0)
            throw new IllegalArgumentException("File CV rỗng.");
        String base64 = java.util.Base64.getEncoder().encodeToString(file);
        String mt = (mimeType == null || mimeType.isBlank()) ? "application/pdf" : mimeType;

        List<Map<String, Object>> parts = List.of(
                Map.of("inline_data", Map.of("mime_type", mt, "data", base64)),
                Map.of("text", """
                    Đây là CV/hồ sơ năng lực của ứng viên. Trích xuất JSON THUẦN:
                    {
                     "summary": "tóm tắt 2-3 câu về kinh nghiệm & thế mạnh",
                     "skills": ["kỹ năng / công nghệ / lĩnh vực nổi bật"],
                     "text": "TOÀN VĂN nội dung CV dạng text thuần, giữ nguyên ngôn ngữ gốc"
                    }
                    """)
        );
        return generateJsonParts(parts, cvSchema());
    }

    /** So khớp CV <-> JD -> {fitScore, matched[], missing[], suggestion}. */
    public JsonNode matchCvJdRaw(String cvText, List<String> cvSkills, String jdBody) {
        String skills = (cvSkills == null || cvSkills.isEmpty()) ? "(không rõ)" : String.join(", ", cvSkills);
        String prompt = """
            Bạn là chuyên gia tuyển dụng. So khớp mức độ phù hợp giữa CV ứng viên và JD.
            KỸ NĂNG CV: %s
            NỘI DUNG CV:
            \"\"\"%s\"\"\"
            JD:
            \"\"\"%s\"\"\"
            Trả JSON THUẦN:
            {
             "fitScore": 0-100 (mức độ phù hợp tổng thể),
             "matched": ["kỹ năng / yêu cầu của JD mà CV ĐÁP ỨNG"],
             "missing": ["kỹ năng / yêu cầu JD mà CV CÒN THIẾU hoặc chưa thể hiện"],
             "suggestion": "2-3 câu gợi ý cải thiện để tăng độ phù hợp"
            }
            Chấm thực tế, không nương tay. Tiếng Việt.
            """.formatted(skills, trim(cvText, 6000), trim(jdBody, 4000));
        return generateJson(prompt, matchSchema());
    }

    /**
     * STT: chuyển audio -> text bằng Gemini (multimodal, gửi audio inline).
     * @param mimeType ví dụ audio/webm, audio/ogg, audio/wav, audio/mp3...
     */
    public String transcribe(byte[] audio, String mimeType, String lang) {
        if (audio == null || audio.length == 0) return "";
        String base64 = java.util.Base64.getEncoder().encodeToString(audio);
        String mt = (mimeType == null || mimeType.isBlank()) ? "audio/webm" : mimeType;
        
        String langHint = "en-EN".equalsIgnoreCase(lang) ? "tiếng Anh" : "tiếng Việt, có thể xen thuật ngữ tiếng Anh";

        List<Map<String, Object>> parts = List.of(
                Map.of("inline_data", Map.of("mime_type", mt, "data", base64)),
                Map.of("text", "Chép chính xác nội dung lời nói trong đoạn audio này (chủ yếu " + langHint + "). "
                        + "Chỉ trả về đúng phần văn bản đã nói, KHÔNG thêm giải thích, KHÔNG thêm dấu ngoặc kép.")
        );
        String text = callGeminiParts(parts, false, null).trim();
        // bỏ ngoặc kép bao ngoài nếu model lỡ thêm
        return text.replaceAll("^[\"']|[\"']$", "").trim();
    }

    /* ===================== low-level Gemini calls ===================== */

    private String generateText(String prompt) {
        return callGemini(prompt, false, null);
    }

    private JsonNode generateJson(String prompt) {
        return generateJson(prompt, null);
    }

    /**
     * @param schema JSON schema (controlled generation) để Gemini bắt buộc trả JSON đúng cấu trúc.
     *               null = chỉ dùng responseMimeType application/json.
     */
    private JsonNode generateJson(String prompt, Map<String, Object> schema) {
        return parseJsonRaw(callGemini(prompt, true, schema));
    }

    /** Gọi Gemini với input đa phương thức (file + text) và bắt buộc trả JSON theo schema. */
    private JsonNode generateJsonParts(List<Map<String, Object>> parts, Map<String, Object> schema) {
        return parseJsonRaw(callGeminiParts(parts, true, schema));
    }

    private JsonNode parseJsonRaw(String raw) {
        String cleaned = extractJson(raw);
        // 1) thử parse trực tiếp
        try {
            return mapper.readTree(cleaned);
        } catch (Exception first) {
            // 2) thử "vá" JSON bị cắt cụt (đóng ngoặc/chuỗi còn thiếu) rồi parse lại
            try {
                JsonNode repaired = mapper.readTree(repairJson(cleaned));
                log.warn("JSON Gemini bị lỗi, đã vá thành công (parse-lại). Lỗi gốc: {}", first.getMessage());
                return repaired;
            } catch (Exception second) {
                log.warn("Parse JSON thất bại kể cả sau khi vá. Raw Gemini output:\n{}", raw);
                String snippet = raw.length() > 300 ? raw.substring(0, 300) + "..." : raw;
                throw new RuntimeException("Không parse được JSON từ Gemini: " + first.getMessage()
                        + " | Output: " + snippet.replaceAll("\\s+", " "));
            }
        }
    }

    private String callGemini(String prompt, boolean json, Map<String, Object> schema) {
        return callGeminiParts(List.of(Map.of("text", prompt)), json, schema);
    }

    @SuppressWarnings("unchecked")
    private String callGeminiParts(List<Map<String, Object>> parts, boolean json, Map<String, Object> schema) {
        if (apiKey == null || apiKey.isBlank())
            throw new IllegalStateException("Chưa cấu hình GEMINI_API_KEY.");

        Map<String, Object> genConfig = new java.util.HashMap<>();
        genConfig.put("temperature", json ? 0.3 : 0.8);
        // Output dài (đặc biệt là scoring) -> để hạn mức lớn tránh bị cắt cụt.
        genConfig.put("maxOutputTokens", json ? 16384 : 4096);
        if (json) genConfig.put("responseMimeType", "application/json");
        // Controlled generation: ép JSON đúng schema -> tránh lỗi thiếu dấu phẩy / thừa văn bản.
        if (json && schema != null) genConfig.put("responseSchema", schema);
        // Tắt thinking cho các model có suy nghĩ (2.5, 3.x) để không bị cắt cụt JSON.
        // Model 2.0 KHÔNG hỗ trợ thinkingConfig nên phải loại trừ (tránh lỗi 400).
        if (isThinkingModel(model)) {
            genConfig.put("thinkingConfig", Map.of("thinkingBudget", 0));
        }

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", parts)),
                "generationConfig", genConfig);

        // API key đi qua header (không đặt trong URL) — tránh key lọt vào log/exception message.
        String uri = "%s/models/%s:generateContent".formatted(baseUrl, model);

        Map<String, Object> resp;
        try {
            resp = http.post().uri(uri)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException e) {
            // Log chi tiết server-side; message trả ra ngoài chỉ chứa status code.
            log.error("Gemini trả lỗi {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalStateException("Gọi Gemini thất bại (HTTP " + e.getStatusCode().value() + "). Vui lòng thử lại.");
        } catch (Exception e) {
            log.error("Không gọi được Gemini: {}", e.toString());
            throw new IllegalStateException("Không kết nối được dịch vụ AI. Vui lòng thử lại.");
        }
        if (resp == null) throw new RuntimeException("Gemini trả về rỗng.");

        try {
            JsonNode root = mapper.valueToTree(resp);
            JsonNode cand = root.path("candidates").path(0);
            String finishReason = cand.path("finishReason").asText("");

            JsonNode ps = cand.path("content").path("parts");
            StringBuilder sb = new StringBuilder();
            ps.forEach(p -> sb.append(p.path("text").asText("")));
            String text = sb.toString();

            if (text.isBlank()) {
                String pf = root.path("promptFeedback").path("blockReason").asText("");
                if (!pf.isBlank())
                    throw new RuntimeException("Gemini chặn nội dung: " + pf);
                if ("MAX_TOKENS".equals(finishReason))
                    throw new RuntimeException("Gemini bị cắt do hết token (MAX_TOKENS) — hãy tăng maxOutputTokens.");
                throw new RuntimeException("Gemini không trả nội dung (finishReason=" + finishReason + ").");
            }
            if ("MAX_TOKENS".equals(finishReason)) {
                // JSON gần như chắc chắn bị cắt cụt -> báo rõ thay vì để Jackson lỗi khó hiểu.
                log.warn("Gemini finishReason=MAX_TOKENS, output có thể bị cắt. Length={}", text.length());
                throw new RuntimeException("Gemini bị cắt do hết token (MAX_TOKENS) — hãy tăng maxOutputTokens hoặc rút gọn JD.");
            }
            return text;
        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new RuntimeException("Lỗi đọc phản hồi Gemini: " + e.getMessage());
        }
    }

    /* ===================== helpers ===================== */
    private static List<String> toStringList(JsonNode arr) {
        List<String> out = new ArrayList<>();
        if (arr != null && arr.isArray()) arr.forEach(n -> out.add(n.asText("")));
        return out;
    }
    /**
     * Trích chuỗi JSON hợp lệ từ output của Gemini:
     * - bỏ code fence ```json ... ```
     * - tìm ký tự mở ({ hoặc [) đầu tiên và cắt đúng ký tự đóng cân bằng tương ứng
     *   (bỏ qua ngoặc nằm trong chuỗi & ký tự escape). Nhờ vậy tránh được phần
     *   văn bản thừa ở trước/sau JSON.
     */
    private static String extractJson(String s) {
        String t = s.trim()
                .replaceAll("(?i)^```json\\s*", "")
                .replaceAll("^```\\s*", "")
                .replaceAll("```\\s*$", "")
                .trim();

        int b = t.indexOf('{'), a = t.indexOf('[');
        int start = (b < 0) ? a : (a < 0 ? b : Math.min(a, b));
        if (start < 0) return t; // không tìm thấy -> để Jackson báo lỗi gốc

        char open = t.charAt(start);
        char close = (open == '{') ? '}' : ']';
        int depth = 0;
        boolean inStr = false, esc = false;
        for (int i = start; i < t.length(); i++) {
            char c = t.charAt(i);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
                continue;
            }
            if (c == '"') { inStr = true; continue; }
            if (c == open) depth++;
            else if (c == close) {
                depth--;
                if (depth == 0) return t.substring(start, i + 1);
            }
        }
        // không cân bằng (bị cắt cụt) -> trả từ start để Jackson báo lỗi rõ ràng
        return t.substring(start);
    }
    /** Model hỗ trợ "thinking" (2.5, 3.x). Loại trừ 1.x và 2.0. */
    private static boolean isThinkingModel(String m) {
        if (m == null) return false;
        return m.contains("2.5") || m.contains("gemini-3");
    }

    private static String nz(String s) { return s == null ? "" : s; }
    private static String trim(String s, int n) { s = nz(s); return s.length() > n ? s.substring(0, n) : s; }

    /* ===================== JSON schemas (controlled generation) ===================== */

    private static Map<String, Object> obj(Map<String, Object> props, List<String> required) {
        Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("type", "OBJECT");
        m.put("properties", props);
        if (required != null) m.put("required", required);
        return m;
    }
    private static Map<String, Object> arr(Map<String, Object> items) {
        return Map.of("type", "ARRAY", "items", items);
    }
    private static Map<String, Object> str() { return Map.of("type", "STRING"); }
    private static Map<String, Object> integer() { return Map.of("type", "INTEGER"); }

    private static Map<String, Object> analyzeSchema() {
        Map<String, Object> topic = obj(new java.util.LinkedHashMap<>(Map.of(
                "name", str(), "why", str(), "points", arr(str()))),
                List.of("name", "why", "points"));
        Map<String, Object> resource = obj(new java.util.LinkedHashMap<>(Map.of(
                "title", str(), "url", str())), List.of("title", "url"));
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("summary", str());
        props.put("topics", arr(topic));
        props.put("commonQuestions", arr(str()));
        props.put("resources", arr(resource));
        return obj(props, List.of("summary", "topics", "commonQuestions", "resources"));
    }

    private static Map<String, Object> cvSchema() {
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("summary", str());
        props.put("skills", arr(str()));
        props.put("text", str());
        return obj(props, List.of("summary", "skills", "text"));
    }

    private static Map<String, Object> matchSchema() {
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("fitScore", integer());
        props.put("matched", arr(str()));
        props.put("missing", arr(str()));
        props.put("suggestion", str());
        return obj(props, List.of("fitScore", "matched", "missing", "suggestion"));
    }

    private static Map<String, Object> jdExtractSchema() {
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("role", str());
        props.put("level", str());
        props.put("company", str());
        props.put("body", str());
        return obj(props, List.of("role", "level", "company", "body"));
    }

    private static String normLevel(String l) {
        if (l == null) return "Middle";
        for (String v : List.of("Intern", "Fresher", "Junior", "Middle", "Senior", "Lead"))
            if (v.equalsIgnoreCase(l.trim())) return v;
        return "Middle";
    }

    private static Map<String, Object> jdStorageSchema() {
        Map<String, Object> concept = obj(new java.util.LinkedHashMap<>(Map.of(
                "title", str(), "why", str(), "core", str())), List.of("title", "why", "core"));
        Map<String, Object> topic = obj(new java.util.LinkedHashMap<>(Map.of(
                "name", str(), "priority", str(), "concepts", arr(concept))),
                List.of("name", "priority", "concepts"));
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("summary", str());
        props.put("skills", arr(str()));
        props.put("topics", arr(topic));
        return obj(props, List.of("summary", "skills", "topics"));
    }

    private static Map<String, Object> scoreSchema() {
        Map<String, Object> crit = obj(new java.util.LinkedHashMap<>(Map.of(
                "key", str(), "score", integer(), "comment", str())),
                List.of("key", "score", "comment"));
        Map<String, Object> per = obj(new java.util.LinkedHashMap<>(Map.of(
                "index", integer(), "score", integer(), "feedback", str())),
                List.of("index", "score", "feedback"));
        Map<String, Object> props = new java.util.LinkedHashMap<>();
        props.put("criteria", arr(crit));
        props.put("perAnswer", arr(per));
        props.put("overallComment", str());
        return obj(props, List.of("criteria", "perAnswer", "overallComment"));
    }

    /* ===================== repair JSON bị cắt cụt ===================== */

    /**
     * Vá JSON bị cắt cụt: đóng chuỗi đang mở, cắt bỏ token cuối dở dang,
     * rồi đóng các ngoặc {} [] còn thiếu theo đúng thứ tự stack.
     * Chỉ dùng như phương án dự phòng khi parse trực tiếp thất bại.
     */
    private static String repairJson(String s) {
        if (s == null || s.isBlank()) return "{}";
        StringBuilder sb = new StringBuilder(s.trim());
        java.util.Deque<Character> stack = new java.util.ArrayDeque<>();
        boolean inStr = false, esc = false;
        for (int i = 0; i < sb.length(); i++) {
            char c = sb.charAt(i);
            if (inStr) {
                if (esc) esc = false;
                else if (c == '\\') esc = true;
                else if (c == '"') inStr = false;
                continue;
            }
            if (c == '"') inStr = true;
            else if (c == '{' || c == '[') stack.push(c);
            else if (c == '}' || c == ']') { if (!stack.isEmpty()) stack.pop(); }
        }
        // đang ở giữa một chuỗi -> đóng chuỗi
        if (inStr) sb.append('"');
        // cắt bỏ mảnh dở dang ở cuối: dấu ',' treo, hoặc 'key:' thiếu value.
        boolean changed = true;
        while (changed) {
            changed = false;
            int end = sb.length();
            while (end > 0 && Character.isWhitespace(sb.charAt(end - 1))) end--;
            sb.setLength(end);
            if (end == 0) break;
            char last = sb.charAt(end - 1);
            if (last == ',') { sb.setLength(end - 1); changed = true; }
            else if (last == ':') {
                sb.setLength(end - 1);                      // bỏ ':'
                int k = sb.length();
                while (k > 0 && Character.isWhitespace(sb.charAt(k - 1))) k--;
                if (k > 0 && sb.charAt(k - 1) == '"') {      // bỏ luôn chuỗi key phía trước
                    k--;                                     // bỏ dấu " đóng
                    while (k > 0 && !(sb.charAt(k - 1) == '"' && (k < 2 || sb.charAt(k - 2) != '\\'))) k--;
                    if (k > 0) k--;                          // bỏ dấu " mở
                }
                sb.setLength(k);
                changed = true;
            }
        }
        // đóng các ngoặc còn thiếu
        while (!stack.isEmpty()) {
            char open = stack.pop();
            sb.append(open == '{' ? '}' : ']');
        }
        return sb.toString();
    }
}
