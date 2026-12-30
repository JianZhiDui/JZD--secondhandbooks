package com.campus.books.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：公开接口（浏览/搜索/课表/估价/登录注册）放行，
 * 其余 /api/** 必须带 Authorization: Bearer <JWT>，解析出的用户ID放 request 属性。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    public static final String USER_ID_ATTR = "authUserId";
    private final JwtService jwtService;

    public AuthInterceptor(JwtService jwtService) { this.jwtService = jwtService; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String path = req.getRequestURI();
        String method = req.getMethod();
        boolean publicPath =
                path.equals("/api/health")
                || path.equals("/api/auth/send-code")
                || path.equals("/api/auth/register")
                || path.equals("/api/auth/login")
                || (path.equals("/api/books") && method.equals("GET"))
                || (path.startsWith("/api/books/") && method.equals("GET")
                    && !path.equals("/api/books/mine"))
                || (path.startsWith("/api/reviews/user/") && method.equals("GET"))
                // 专业字典公开：注册页未登录也要拉取（卖家主页仍需登录）
                || (path.equals("/api/majors") && method.equals("GET"));
        if (publicPath) return true;

        String header = req.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return unauthorized(resp, "请先登录");
        }
        try {
            Long userId = jwtService.parseUserId(header.substring(7).trim());
            req.setAttribute(USER_ID_ATTR, userId);
            return true;
        } catch (Exception e) {
            return unauthorized(resp, "登录已过期，请重新登录");
        }
    }

    private boolean unauthorized(HttpServletResponse resp, String msg) throws Exception {
        resp.setStatus(401);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"error\":\"" + msg + "\"}");
        return false;
    }

    public static Long currentUserId(HttpServletRequest req) {
        Object v = req.getAttribute(USER_ID_ATTR);
        if (v == null) throw new IllegalStateException("未登录");
        return (Long) v;
    }
}
