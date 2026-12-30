package com.campus.books.config;

import com.campus.books.entity.User;
import com.campus.books.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 预置数据（v7）：只初始化管理员账号，不再创建任何演示账号/预置书籍。
 * 管理员：邮箱走环境变量 ADMIN_EMAIL（默认站长邮箱，见 application.yml），
 * 初始密码由环境变量 ADMIN_INITIAL_PASSWORD 注入（不写代码/日志/README），
 * 首次登录后请立即在个人中心改密码；改过之后重启不会被重置。
 * 线上已有的演示数据由 db/migration-v7.sql 的清理段删除（部署前先备份）。
 */
@Component
public class DataInitializer implements CommandLineRunner {
    private final UserRepository users;
    private final String adminEmail;
    private final String adminInitialPassword;

    public DataInitializer(UserRepository users,
                           @Value("${app.admin.email:uaena@qq.com}") String adminEmail,
                           @Value("${ADMIN_INITIAL_PASSWORD:}") String adminInitialPassword) {
        this.users = users;
        this.adminEmail = adminEmail.trim().toLowerCase();
        this.adminInitialPassword = adminInitialPassword;
    }

    /** 管理员初始化：不存在则创建；已存在只确保角色/状态，不重置密码。 */
    private void ensureAdmin() {
        var existing = users.findByEmail(adminEmail);
        if (existing.isPresent()) {
            User u = existing.get();
            boolean dirty = false;
            if (!"ADMIN".equals(u.getRole())) { u.setRole("ADMIN"); dirty = true; }
            if ("DELETED".equals(u.getStatus())) {
                u.setStatus("ACTIVE"); u.setDeletedAt(null); dirty = true;
            }
            if (dirty) users.save(u);
            return;
        }
        User admin = new User();
        admin.setEmail(adminEmail);
        if (adminInitialPassword == null || adminInitialPassword.isBlank()) return;
        admin.setPasswordHash(new BCryptPasswordEncoder().encode(adminInitialPassword));
        admin.setNickname("管理员");
        admin.setMajor("软件工程");
        admin.setGrade(2);
        admin.setDorm("校内");
        admin.setCredit(120);
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        users.save(admin);
    }

    @Override
    public void run(String... args) {
        ensureAdmin();
    }
}
