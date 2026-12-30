package com.campus.books.controller;

import com.campus.books.dto.Dtos.MajorGroupView;
import com.campus.books.service.MajorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 专业字典（v7，公开，注册页未登录也要用）：
 * 返回 [{college, majors:[...]}] 按学院分组。
 */
@RestController
public class MajorController {
    private final MajorService majors;

    public MajorController(MajorService majors) { this.majors = majors; }

    @GetMapping("/api/majors")
    public List<MajorGroupView> majors() {
        return majors.groups();
    }
}
