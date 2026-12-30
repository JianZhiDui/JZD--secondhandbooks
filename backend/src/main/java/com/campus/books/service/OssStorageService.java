package com.campus.books.service;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.ObjectMetadata;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * 阿里云 OSS 图片存储：书籍实拍图上传。
 *
 * 配置全部走环境变量（application.yml 的 app.oss.* 占位）：
 *   OSS_ENDPOINT / OSS_BUCKET / OSS_ACCESS_KEY_ID / OSS_ACCESS_KEY_SECRET
 *   可选 OSS_PUBLIC_BASE_URL（自定义域名/CDN 前缀）、OSS_KEY_PREFIX。
 * 绝不要把真实 AccessKey 写进代码或提交到仓库。
 *
 * 未配置时 isConfigured()=false，上传直接抛 OssNotConfiguredException（503），
 * 前端明确提示并走本地演示兜底，绝不假装上传成功。
 */
@Service
public class OssStorageService {
    private static final Logger log = LoggerFactory.getLogger(OssStorageService.class);

    /** 单张上限 10MB（与 application.yml multipart、前端校验一致）。 */
    public static final long MAX_BYTES = 10L * 1024 * 1024;

    private final String endpoint;
    private final String bucket;
    private final String accessKeyId;
    private final String accessKeySecret;
    private final String publicBaseUrl;
    private final String keyPrefix;
    private final String avatarKeyPrefix;

    public OssStorageService(
            @Value("${app.oss.endpoint:}") String endpoint,
            @Value("${app.oss.bucket:}") String bucket,
            @Value("${app.oss.access-key-id:}") String accessKeyId,
            @Value("${app.oss.access-key-secret:}") String accessKeySecret,
            @Value("${app.oss.public-base-url:}") String publicBaseUrl,
            @Value("${app.oss.key-prefix:books/}") String keyPrefix,
            @Value("${app.oss.avatar-key-prefix:avatars/}") String avatarKeyPrefix) {
        this.endpoint = trim(endpoint);
        this.bucket = trim(bucket);
        this.accessKeyId = trim(accessKeyId);
        this.accessKeySecret = trim(accessKeySecret);
        this.publicBaseUrl = trim(publicBaseUrl);
        this.keyPrefix = (keyPrefix == null || keyPrefix.isBlank()) ? "books/" : keyPrefix.trim();
        this.avatarKeyPrefix = (avatarKeyPrefix == null || avatarKeyPrefix.isBlank())
                ? "avatars/" : avatarKeyPrefix.trim();
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    /** 四项必填配置齐全才算启用。 */
    public boolean isConfigured() {
        return !endpoint.isEmpty() && !bucket.isEmpty()
                && !accessKeyId.isEmpty() && !accessKeySecret.isEmpty();
    }

    /** OSS 未配置：503，前端据此明确提示 + 本地演示兜底。 */
    public static class OssNotConfiguredException extends RuntimeException {
        public OssNotConfiguredException(String msg) { super(msg); }
    }

    /**
     * 上传一张书籍图片，返回公网 URL。
     * 校验：非空、≤10MB、扩展名与文件头（魔数）都必须是 jpg/png/webp，
     * 防止把改后缀的任意文件传进 Bucket。
     */
    public String uploadBookImage(MultipartFile file, Long userId) {
        return upload(file, userId, keyPrefix);
    }

    /** 上传一张头像图片（v7），key 走头像前缀，其余校验与书籍图片一致。 */
    public String uploadAvatar(MultipartFile file, Long userId) {
        return upload(file, userId, avatarKeyPrefix);
    }

    private String upload(MultipartFile file, Long userId, String prefix) {
        if (!isConfigured()) {
            throw new OssNotConfiguredException(
                    "阿里云 OSS 未配置，图片无法上传到云端。请在后端设置环境变量 "
                    + "OSS_ENDPOINT/OSS_BUCKET/OSS_ACCESS_KEY_ID/OSS_ACCESS_KEY_SECRET 后重启。");
        }
        ImageType type = validate(file);
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String key = prefix + month + "/" + userId + "-"
                + UUID.randomUUID().toString().replace("-", "") + "." + type.ext;

        ObjectMetadata meta = new ObjectMetadata();
        meta.setContentLength(file.getSize());
        meta.setContentType(type.contentType);
        // 图片内容不变（key 带 UUID），可长缓存，省 OSS 流量费
        meta.setCacheControl("public, max-age=31536000, immutable");

        OSS client = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try (InputStream in = file.getInputStream()) {
            client.putObject(bucket, key, in, meta);
        } catch (OSSException | ClientException e) {
            log.error("OSS 上传失败 key={} code={}", key,
                    e instanceof OSSException oe ? oe.getErrorCode() : "client", e);
            throw new IllegalArgumentException(
                    "图片上传到阿里云 OSS 失败，请检查 Bucket/密钥/地域配置后重试");
        } catch (IOException e) {
            throw new IllegalArgumentException("读取图片失败，请重新选择");
        } finally {
            client.shutdown();
        }
        return publicUrl(key);
    }

    /** 公网地址：优先自定义域名前缀，否则 https://{bucket}.{endpoint-host}/{key}。 */
    String publicUrl(String key) {
        if (!publicBaseUrl.isEmpty()) {
            return publicBaseUrl.replaceAll("/+$", "") + "/" + key;
        }
        String host = endpoint.replaceFirst("^https?://", "").replaceAll("/+$", "");
        return "https://" + bucket + "." + host + "/" + key;
    }

    private record ImageType(String ext, String contentType) {}

    private static final Map<String, ImageType> BY_EXT = Map.of(
            "jpg", new ImageType("jpg", "image/jpeg"),
            "jpeg", new ImageType("jpg", "image/jpeg"),
            "png", new ImageType("png", "image/png"),
            "webp", new ImageType("webp", "image/webp"));

    static ImageType validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的图片");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("图片太大了，单张不能超过 10MB");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = name.contains(".")
                ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        ImageType byExt = BY_EXT.get(ext);
        if (byExt == null) {
            throw new IllegalArgumentException("只支持 jpg/png/webp 图片");
        }
        // 魔数校验：文件头必须与扩展名一致
        byte[] head = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            throw new IllegalArgumentException("读取图片失败，请重新选择");
        }
        boolean ok = switch (byExt.ext) {
            case "jpg" -> n >= 3
                    && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8
                    && (head[2] & 0xFF) == 0xFF;
            case "png" -> n >= 8
                    && (head[0] & 0xFF) == 0x89 && head[1] == 'P'
                    && head[2] == 'N' && head[3] == 'G';
            case "webp" -> n >= 12
                    && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P';
            default -> false;
        };
        if (!ok) {
            throw new IllegalArgumentException("图片文件已损坏或格式与后缀不一致，请换一张 jpg/png/webp");
        }
        return byExt;
    }
}
