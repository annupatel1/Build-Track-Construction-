package com.construction.construction_management.assistant;

import com.construction.construction_management.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Public + authenticated assistant endpoint for general construction estimates and BuildTrack help.
 * Protected by stricter per-IP limits for anonymous visitors and per-user limits when signed in.
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    private final AssistantService assistantService;
    private final AssistantRateLimiter rateLimiter;

    public AssistantController(AssistantService assistantService, AssistantRateLimiter rateLimiter) {
        this.assistantService = assistantService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "enabled", true,
                "liveAi", assistantService.isLiveAiEnabled());
    }

    @PostMapping("/chat")
    public AssistantChatResponse chat(@Valid @RequestBody AssistantChatRequest request,
                                      HttpServletRequest httpRequest) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails details) {
            rateLimiter.checkAndRecord("user:" + details.getUser().getId(), true);
        } else {
            String ip = httpRequest.getRemoteAddr();
            rateLimiter.checkAndRecord("ip:" + (ip == null || ip.isBlank() ? "unknown" : ip), false);
        }
        return assistantService.chat(request);
    }
}
