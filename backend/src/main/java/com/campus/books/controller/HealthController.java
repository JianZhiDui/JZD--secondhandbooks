package com.campus.books.controller;

import com.campus.books.service.OssStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 健康检查：前端启动时探活，区分"后端未启动"和"接口报错"。 */
@RestController
public class HealthController {
    private final boolean mailDemoMode;
    private final OssStorageService oss;

    public HealthController(@Value("${app.mail.demo-mode:false}") boolean mailDemoMode,
                            OssStorageService oss) {
        this.mailDemoMode = mailDemoMode;
        this.oss = oss;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok", "mailDemoMode", mailDemoMode,
                "ossConfigured", oss.isConfigured());
    }
}
