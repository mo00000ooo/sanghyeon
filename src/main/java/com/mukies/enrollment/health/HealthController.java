package com.mukies.enrollment.health;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 초기 데이터를 만든 뒤에 서버 포트가 열리므로, 응답이 온다면 모든 API를 쓸 수 있는 상태다. */
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
