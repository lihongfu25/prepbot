package com.jdinterview.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jdinterview.dto.Dtos.*;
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

        JsonNode j = generateJson(prompt);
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
                ? "Đây là câu hỏi MỞ ĐẦU. Chào ứng viên ngắn gọn rồi đặt câu hỏi đầu tiên (giới thiệu bản thân / kinh nghiệm liên quan JD)."
                : """
                  Lịch sử hội thoại:
                  %s

                  Dựa trên câu trả lời GẦN NHẤT của ứng viên: nếu còn điểm đáng đào sâu/chưa rõ/nhắc tới điều thú vị → đặt câu hỏi FOLLOW-UP khai thác chính nội dung đó (nhắc lại chi tiết họ vừa nói để tăng tính chân thật). Nếu đã đủ rõ → chuyển sang chủ đề/kỹ năng mới theo JD.
                  """.formatted(convo);

        String prompt = """
            Bạn đóng vai NHÀ PHỎNG VẤN cho vị trí "%s" cấp "%s", loại "%s".
            JD: \"\"\"%s\"\"\"
            %s
            Chỉ trả về DUY NHẤT 1 câu hỏi tiếp theo bằng tiếng Việt, tự nhiên như người thật, ngắn gọn (1-3 câu), KHÔNG đánh số, KHÔNG giải thích thêm.
            """.formatted(nz(req.role()), nz(req.level()), nz(req.interviewType()),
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

        return generateJson(prompt);
    }

    /* ===================== low-level Gemini calls ===================== */

    private String generateText(String prompt) {
        return callGemini(prompt, false);
    }

    private JsonNode generateJson(String prompt) {
        String raw = callGemini(prompt, true);
        try {
            return mapper.readTree(stripFences(raw));
        } catch (Exception e) {
            throw new RuntimeException("Không parse được JSON từ Gemini: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String callGemini(String prompt, boolean json) {
        if (apiKey == null || apiKey.isBlank())
            throw new IllegalStateException("Chưa cấu hình GEMINI_API_KEY.");

        Map<String, Object> genConfig = new java.util.HashMap<>();
        genConfig.put("temperature", json ? 0.4 : 0.8);
        genConfig.put("maxOutputTokens", 2048);
        if (json) genConfig.put("responseMimeType", "application/json");

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("role", "user",
                        "parts", List.of(Map.of("text", prompt)))),
                "generationConfig", genConfig);

        String uri = "%s/models/%s:generateContent?key=%s".formatted(baseUrl, model, apiKey);

        Map<String, Object> resp;
        try {
            resp = http.post().uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .block();
        } catch (Exception e) {
            throw new RuntimeException("Gọi Gemini thất bại: " + e.getMessage());
        }
        if (resp == null) throw new RuntimeException("Gemini trả về rỗng.");

        try {
            JsonNode root = mapper.valueToTree(resp);
            JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
            StringBuilder sb = new StringBuilder();
            parts.forEach(p -> sb.append(p.path("text").asText("")));
            String text = sb.toString();
            if (text.isBlank())
                throw new RuntimeException("Gemini không trả nội dung (có thể bị chặn an toàn).");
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
    private static String stripFences(String s) {
        String t = s.trim().replaceAll("(?i)^```json\\s*", "").replaceAll("^```\\s*", "").replaceAll("```$", "").trim();
        int b = t.indexOf('{'), a = t.indexOf('[');
        int start = (b < 0) ? a : (a < 0 ? b : Math.min(a, b));
        return start > 0 ? t.substring(start) : t;
    }
    private static String nz(String s) { return s == null ? "" : s; }
    private static String trim(String s, int n) { s = nz(s); return s.length() > n ? s.substring(0, n) : s; }
}
