package com.construction.construction_management;

import com.construction.construction_management.assistant.AssistantRateLimiter;
import com.construction.construction_management.exception.TooManyRequestsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AssistantIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    void statusEndpointIsPublicAndDoesNotExposeSecrets() throws Exception {
        mockMvc.perform(get("/api/assistant/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.liveAi").value(false));
    }

    @Test
    void publicVisitorGetsRealisticEstimateFor2000SqFt() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(req -> { req.setRemoteAddr("10.10.10.1"); return req; })
                        .content("{\"message\":\"how much money need to build 2000 sq. feet area\",\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("QUICK_GUIDE"))
                .andExpect(jsonPath("$.reply", containsString("2,000 sq ft")))
                .andExpect(jsonPath("$.reply", containsString("₹28.00 Lakh – ₹34.00 Lakh")))
                .andExpect(jsonPath("$.reply", containsString("₹36.00 Lakh – ₹46.00 Lakh")))
                .andExpect(jsonPath("$.reply", containsString("840 bags")))
                .andExpect(jsonPath("$.note", containsString("Rough estimate only")));
    }

    @Test
    void handlesGajAndFloorsConversion() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(req -> { req.setRemoteAddr("10.10.10.2"); return req; })
                        .content("{\"message\":\"Cost for 100 gaj G+1 house\",\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply", containsString("1,800 sq ft")))
                .andExpect(jsonPath("$.reply", containsString("2 floors")));
    }

    @Test
    void respondsInHindiWhenRequested() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(req -> { req.setRemoteAddr("10.10.10.3"); return req; })
                        .content("{\"message\":\"2000 sq ft घर का खर्च\",\"language\":\"hi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply", containsString("वर्ग फुट")))
                .andExpect(jsonPath("$.reply", containsString("सीमेंट")));
    }

    @Test
    void rejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(req -> { req.setRemoteAddr("10.10.10.4"); return req; })
                        .content("{\"message\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rateLimiterEnforcesStricterLimitForAnonymousVisitors() {
        AssistantRateLimiter limiter = new AssistantRateLimiter(2, 5);
        limiter.checkAndRecord("ip:1.2.3.4", false);
        limiter.checkAndRecord("ip:1.2.3.4", false);
        assertThrows(TooManyRequestsException.class, () -> limiter.checkAndRecord("ip:1.2.3.4", false));

        // Authenticated user has a higher limit
        for (int i = 0; i < 5; i++) {
            limiter.checkAndRecord("user:99", true);
        }
        assertThrows(TooManyRequestsException.class, () -> limiter.checkAndRecord("user:99", true));
    }

    @Test
    void publicEndpointReturns429AfterAnonymousIpLimit() throws Exception {
        for (int i = 0; i < 15; i++) {
            mockMvc.perform(post("/api/assistant/chat")
                            .contentType(MediaType.APPLICATION_JSON)
                            .with(req -> { req.setRemoteAddr("192.0.2.55"); return req; })
                            .content("{\"message\":\"hello\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/assistant/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .with(req -> { req.setRemoteAddr("192.0.2.55"); return req; })
                        .content("{\"message\":\"hello\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }
}
