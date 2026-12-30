package com.campus.books.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * 发验证码邮件。
 * 演示模式（app.mail.demo-mode=true）：不真发，验证码打日志并由接口返回 demoCode，
 * 方便没配 QQ SMTP 时也能完整演示注册流程。
 * 正式模式：JavaMail 走 QQ SMTP（smtp.qq.com:465 SSL，密码填邮箱授权码）。
 */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean demoMode;
    private final String from;
    private final String fromName;

    public MailService(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${app.mail.demo-mode:false}") boolean demoMode,
                       @Value("${spring.mail.username:}") String from,
                       @Value("${app.mail.from-name:书香校园}") String fromName) {
        this.mailSender = mailSender;
        this.demoMode = demoMode;
        this.from = from;
        this.fromName = fromName;
    }

    public boolean isDemoMode() { return demoMode; }

    public void sendVerificationCode(String toEmail, String code, int expireMinutes) {
        if (demoMode) {
            log.info("[演示模式] 验证码 {} -> {}（{} 分钟内有效）", code, toEmail, expireMinutes);
            return;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || from == null || from.isBlank()
                || from.contains("your_qq")) {
            throw new IllegalArgumentException(
                "后端邮件未配置：请在后端设置 MAIL_USERNAME（发件QQ邮箱）和 MAIL_PASSWORD（SMTP授权码，不是QQ密码）后重启");
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(fromName + " <" + from + ">");
        msg.setTo(toEmail);
        msg.setSubject("【书香校园】注册验证码：" + code);
        msg.setText("你好，你正在注册书香校园二手教材平台。\n\n"
                + "验证码：" + code + "（" + expireMinutes + " 分钟内有效）\n\n"
                + "如果不是你本人操作，请忽略这封邮件。");
        try {
            sender.send(msg);
        } catch (RuntimeException e) {
            log.error("验证码邮件发送失败 to={}", toEmail, e);
            throw new IllegalArgumentException(
                "验证码邮件发送失败，请检查后端 QQ SMTP 配置（授权码是否有效、465 端口是否通）");
        }
    }
}
