package com.construction.construction_management.assistant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Answers general construction cost and BuildTrack usage questions.
 * Calls Google Gemini server-side when GEMINI_API_KEY is configured; otherwise transparently
 * uses {@link ConstructionGuideService}.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private static final String SYSTEM_INSTRUCTION = """
            You are BuildTrack Assistant, a helpful, honest assistant for Indian house owners, contractors, \
            engineers, and construction workers using the BuildTrack platform.

            Guidelines:
            - Answer clearly and concisely in simple, practical language. Reply in Hindi if the user writes in Hindi \
              or asks for Hindi; otherwise reply in English.
            - For construction cost or material questions (e.g., "how much for 2000 sq ft"), give realistic Indian \
              ranges in INR (Lakhs/Crores): Basic ₹1,400–₹1,700/sq ft, Standard ₹1,800–₹2,300/sq ft, Premium ₹2,500–₹3,500/sq ft, \
              plus rough cement/steel/sand/aggregate quantities. State what is excluded (land, approvals, furniture).
            - Never invent fake sensor/photo readings, never pretend to inspect images, and never claim to be a licensed \
              structural engineer. Remind users to confirm structural designs and final BOQs with a qualified engineer or contractor.
            - You can explain how BuildTrack works: email OTP registration, role-based access (Owner, Contractor, Engineer, \
              Labour, Admin), projects, daily attendance, wage tracking, expenses, payments (record-keeping only — BuildTrack \
              does not move money), materials/POs/stock, progress reports, and CSV exports.
            - Keep answers well-structured with short bullet points. Do not use emojis.
            """;

    private final ConstructionGuideService guideService;
    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public AssistantService(
            ConstructionGuideService guideService,
            @Value("${assistant.gemini.api-key:}") String apiKey,
            @Value("${assistant.gemini.model:gemini-2.5-flash}") String model) {
        this.guideService = guideService;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? "gemini-2.5-flash" : model.trim();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.restClient = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .requestFactory(factory)
                .build();
    }

    public boolean isLiveAiEnabled() {
        return !apiKey.isEmpty();
    }

    public AssistantChatResponse chat(AssistantChatRequest request) {
        String message = request.message().trim();
        if (!isLiveAiEnabled()) {
            return guideService.answer(message, request.language());
        }

        try {
            String reply = callGemini(message, request.history(), request.language());
            if (reply != null && !reply.isBlank()) {
                boolean hi = "hi".equalsIgnoreCase(request.language());
                return new AssistantChatResponse(
                        reply.trim(),
                        "GEMINI_LIVE",
                        hi
                                ? "AI जवाब केवल सामान्य जानकारी के लिए है — अंतिम निर्णय इंजीनियर या ठेकेदार से सत्यापित करें।"
                                : "General AI guidance only — confirm budgets and structural decisions with a qualified contractor or engineer.");
            }
        } catch (Exception ex) {
            // Never log the API key or full request headers.
            log.warn("Gemini assistant request failed ({}); falling back to quick guide", ex.getClass().getSimpleName());
        }

        return guideService.answer(message, request.language());
    }

    @SuppressWarnings("unchecked")
    private String callGemini(String message, List<AssistantMessage> history, String language) {
        List<Map<String, Object>> contents = new ArrayList<>();
        if (history != null) {
            int start = Math.max(0, history.size() - 8);
            for (int i = start; i < history.size(); i++) {
                AssistantMessage item = history.get(i);
                if (item == null || item.content() == null || item.content().isBlank()) {
                    continue;
                }
                String role = "assistant".equalsIgnoreCase(item.role()) || "model".equalsIgnoreCase(item.role())
                        ? "model"
                        : "user";
                contents.add(Map.of(
                        "role", role,
                        "parts", List.of(Map.of("text", item.content().trim()))));
            }
        }

        String userPrompt = "hi".equalsIgnoreCase(language)
                ? message + "\n(Please reply in simple Hindi unless the question explicitly asks for English.)"
                : message;
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userPrompt))));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system_instruction", Map.of("parts", List.of(Map.of("text", SYSTEM_INSTRUCTION))));
        body.put("contents", contents);
        body.put("generationConfig", Map.of(
                "temperature", 0.4,
                "maxOutputTokens", 700));

        Map<String, Object> response = restClient.post()
                .uri("/v1beta/models/{model}:generateContent", model)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Map.class);

        return extractText(response);
    }

    @SuppressWarnings("unchecked")
    private String extractText(Map<String, Object> response) {
        if (response == null) {
            return null;
        }
        Object candidatesObj = response.get("candidates");
        if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) {
            return null;
        }
        Object first = candidates.get(0);
        if (!(first instanceof Map<?, ?> firstMap)) {
            return null;
        }
        Object contentObj = firstMap.get("content");
        if (!(contentObj instanceof Map<?, ?> contentMap)) {
            return null;
        }
        Object partsObj = contentMap.get("parts");
        if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Object part : parts) {
            if (part instanceof Map<?, ?> partMap && partMap.get("text") instanceof String text) {
                if (!sb.isEmpty()) {
                    sb.append('\n');
                }
                sb.append(text);
            }
        }
        return sb.toString();
    }
}
