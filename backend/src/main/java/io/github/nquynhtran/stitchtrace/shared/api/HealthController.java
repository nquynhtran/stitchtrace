package io.github.nquynhtran.stitchtrace.shared.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping("/api/v1/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "stitchtrace");
    }

    public record HealthResponse(String status, String service) {
    }
}