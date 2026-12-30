package com.campus.books.service;

import com.campus.books.dto.Dtos.MajorGroupView;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 专业字典（v7）：按学院分组，覆盖武汉职业技术大学主要学院的专业大类。
 * 前端注册/资料/发布页从 GET /api/majors 拉取（离线时前端有兜底列表）；
 * 后端校验：major 必须在字典内，或为「通用」，或「其他：xxx」自定义。
 * 字典是专业大类列举，不追求与学校当年招生目录逐字一致；
 * 没列到的专业走「其他：xxx」即可。
 */
@Service
public class MajorService {

    private static final Map<String, List<String>> GROUPS = new LinkedHashMap<>();

    static {
        GROUPS.put("计算机学院", List.of(
                "计算机应用技术", "计算机科学与技术", "软件技术", "软件工程",
                "大数据技术", "人工智能技术应用", "计算机网络技术",
                "信息安全技术应用", "移动应用开发"));
        GROUPS.put("电子信息工程学院", List.of(
                "电子信息工程技术", "电子信息", "应用电子技术", "通信技术",
                "现代移动通信技术", "物联网应用技术", "集成电路技术"));
        GROUPS.put("机电工程学院", List.of(
                "机电一体化技术", "电气自动化技术", "工业机器人技术",
                "数控技术", "机械制造及自动化", "模具设计与制造"));
        GROUPS.put("建筑工程学院", List.of(
                "建筑工程技术", "工程造价", "建筑装饰工程技术",
                "建设工程管理", "市政工程技术", "道路与桥梁工程技术"));
        GROUPS.put("商学院", List.of(
                "工商管理", "市场营销", "电子商务", "大数据与会计",
                "金融服务与管理", "现代物流管理", "商务管理"));
        GROUPS.put("旅游与航空服务学院", List.of(
                "旅游管理", "酒店管理与数字化运营", "空中乘务",
                "民航运输服务", "高速铁路客运服务"));
        GROUPS.put("艺术设计学院", List.of(
                "艺术设计", "视觉传达设计", "环境艺术设计",
                "数字媒体艺术设计", "产品艺术设计", "服装与服饰设计"));
        GROUPS.put("生物工程学院", List.of(
                "生物制药技术", "药品生产技术", "食品检验检测技术",
                "环境监测技术", "化妆品技术"));
        GROUPS.put("汽车工程学院", List.of(
                "汽车制造与试验技术", "新能源汽车技术", "汽车检测与维修技术",
                "汽车电子技术", "智能网联汽车技术"));
        GROUPS.put("外语外贸学院", List.of(
                "商务英语", "应用英语", "国际经济与贸易",
                "跨境电子商务", "商务日语"));
        GROUPS.put("文化与传媒学院", List.of(
                "新闻采编与制作", "传播与策划", "网络直播与运营", "影视编导"));
        GROUPS.put("其他", List.of("通用", "其他"));
    }

    private static final Set<String> ALL = GROUPS.values().stream()
            .flatMap(List::stream).collect(Collectors.toUnmodifiableSet());

    /** GET /api/majors：[{college, majors:[...]}]，顺序即前端展示顺序。 */
    public List<MajorGroupView> groups() {
        return GROUPS.entrySet().stream()
                .map(e -> new MajorGroupView(e.getKey(), e.getValue()))
                .toList();
    }

    /**
     * 校验并规范化 major：null/空白返回 null（专业可选）；
     * 字典内原样返回；「其他：xxx」/「其他:xxx」统一成全角冒号；
     * 其余抛中文错误。长度上限 50（与数据库列一致）。
     */
    public String validateMajor(String major) {
        if (major == null || major.isBlank()) return null;
        String m = major.trim();
        if (m.length() > 50) {
            throw new IllegalArgumentException("专业名称太长，请控制在 50 字以内");
        }
        if (ALL.contains(m)) return m;
        String suffix = null;
        if (m.startsWith("其他：")) suffix = m.substring("其他：".length()).trim();
        else if (m.startsWith("其他:")) suffix = m.substring("其他:".length()).trim();
        if (suffix != null) {
            if (suffix.isEmpty()) {
                throw new IllegalArgumentException("请在「其他：」后面写明你的专业");
            }
            String normalized = "其他：" + suffix;
            if (normalized.length() > 50) {
                throw new IllegalArgumentException("专业名称太长，请控制在 50 字以内");
            }
            return normalized;
        }
        throw new IllegalArgumentException(
                "专业不在可选列表中，请从列表中选择，或填写「其他：你的专业」");
    }
}
