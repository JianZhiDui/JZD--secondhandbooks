package com.campus.books.service;

import com.campus.books.dto.Dtos.IsbnView;
import com.campus.books.entity.Book;
import com.campus.books.repository.BookRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ISBN 自动填书信息（v8）：本地教材库（classpath isbn-catalog.tsv，上百本常见教材）
 * 优先秒回，其次查平台已发布过的书（同学发布即沉淀，越用越全），
 * 最后并行查 OpenLibrary / Google Books（短超时）。
 * 查不到返回 found=false 并说明请手动填写，绝不编造书目信息；
 * 查不到也短时缓存（10 分钟），避免重复等待。
 */
@Service
public class IsbnService {
    private static final Logger log = LoggerFactory.getLogger(IsbnService.class);
    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(800);
    private static final Duration REQUEST_TIMEOUT = Duration.ofMillis(1200);
    private static final Pattern EDITION_PATTERN =
            Pattern.compile("第\\s*[一二三四五六七八九十百0-9]+\\s*版");

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final Map<String, IsbnView> cache = new ConcurrentHashMap<>();
    /** 查不到的短时缓存：isbn -> 过期时间戳，避免重复等外部接口 */
    private final Map<String, Long> negativeCache = new ConcurrentHashMap<>();
    private static final long NEGATIVE_TTL_MS = 10 * 60 * 1000L;
    private final BookRepository books;
    private final Map<String, LocalBook> catalog = loadCatalog();

    @Autowired
    public IsbnService(BookRepository books) { this.books = books; }

    /** 本地常见教材字典：外部接口全挂时的兜底（原价为大致定价，用户可改）。 */
    private record LocalBook(String title, String author, String publisher,
                             String edition, BigDecimal origPrice) {}

    private static final Map<String, LocalBook> LOCAL = Map.ofEntries(
            Map.entry("9787040396638", new LocalBook("高等数学（第七版）上册",
                    "同济大学数学系", "高等教育出版社", "第七版", new BigDecimal("49"))),
            Map.entry("9787040396614", new LocalBook("线性代数（第六版）",
                    "同济大学数学系", "高等教育出版社", "第六版", new BigDecimal("35"))),
            Map.entry("9787040238969", new LocalBook("概率论与数理统计（第四版）",
                    "盛骤", "高等教育出版社", "第四版", new BigDecimal("38"))),
            Map.entry("9787302147510", new LocalBook("数据结构（C语言版）",
                    "严蔚敏", "清华大学出版社", null, new BigDecimal("45"))),
            Map.entry("9787302481447", new LocalBook("C程序设计（第五版）",
                    "谭浩强", "清华大学出版社", "第五版", new BigDecimal("39"))),
            Map.entry("9787121411748", new LocalBook("计算机网络（第八版）",
                    "谢希仁", "电子工业出版社", "第八版", new BigDecimal("59"))),
            Map.entry("9787115546081", new LocalBook("Python编程：从入门到实践（第2版）",
                    "Eric Matthes", "人民邮电出版社", "第2版", new BigDecimal("89"))));

    /** 规范化 ISBN：去掉连字符/空格，转大写；空白返回 null。 */
    public static String normalizeIsbn(String isbn) {
        if (isbn == null) return null;
        String s = isbn.replaceAll("[-\\s]", "").toUpperCase();
        if (s.isEmpty()) return null;
        // ISBN-10 转 ISBN-13（978 前缀 + 重算校验位），与本地库/发布数据统一
        if (s.matches("\\d{9}[\\dX]")) {
            String core = "978" + s.substring(0, 9);
            int sum = 0;
            for (int i = 0; i < 12; i++) sum += (core.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            s = core + ((10 - sum % 10) % 10);
        }
        return s;
    }

    public IsbnView lookup(String rawIsbn) {
        String isbn = normalizeIsbn(rawIsbn);
        if (isbn == null || !isbn.matches("^(\\d{9}[\\dX]|\\d{13})$")) {
            return notFound(isbn, "ISBN 格式不正确（应为 10 位或 13 位），请核对或手动填写书籍信息");
        }
        IsbnView cached = cache.get(isbn);
        if (cached != null) return cached;
        Long negUntil = negativeCache.get(isbn);
        if (negUntil != null && negUntil > System.currentTimeMillis()) {
            return notFound(isbn, "未查到该 ISBN 的书籍信息，请手动填写书名、作者等信息");
        }

        // 1) 本地教材库优先，秒回
        IsbnView result = fromLocal(isbn);
        // 2) 平台已发布过的书（沉淀库）
        if (result == null) result = fromPublished(isbn);
        // 3) 外部源并行查询，短超时，谁先查到用谁
        if (result == null) result = fromExternal(isbn);
        if (result == null) {
            negativeCache.put(isbn, System.currentTimeMillis() + NEGATIVE_TTL_MS);
            return notFound(isbn, "未查到该 ISBN 的书籍信息，请手动填写书名、作者等信息");
        }
        cache.put(isbn, result);
        return result;
    }

    private IsbnView notFound(String isbn, String message) {
        return new IsbnView(false, isbn, null, null, null, null, null, null, null, message);
    }

    private IsbnView found(String isbn, String title, String author, String publisher,
                           String edition, BigDecimal origPrice, String coverUrl,
                           String source) {
        return new IsbnView(true, isbn, title, author, publisher,
                edition != null ? edition : extractEdition(title),
                origPrice, coverUrl, source, "已自动填入书籍信息，请核对后再发布");
    }

    /** 从书名里提取版次，如「高等数学（第七版）」->「第七版」。 */
    static String extractEdition(String title) {
        if (title == null) return null;
        Matcher m = EDITION_PATTERN.matcher(title);
        return m.find() ? m.group().replaceAll("\\s", "") : null;
    }

    // ---------- OpenLibrary ----------
    private IsbnView fromOpenLibrary(String isbn) {
        try {
            String url = "https://openlibrary.org/api/books?bibkeys=ISBN:" + isbn
                    + "&jscmd=data&format=json";
            JsonNode root = getJson(url);
            if (root == null) return null;
            JsonNode book = root.get("ISBN:" + isbn);
            if (book == null || !book.hasNonNull("title")) return null;
            return found(isbn,
                    text(book, "title"),
                    joinNames(book.get("authors")),
                    joinNames(book.get("publishers")),
                    null, null,
                    text(book.get("cover"), "medium"),
                    "OpenLibrary");
        } catch (Exception e) {
            log.debug("OpenLibrary 查询失败 isbn={}: {}", isbn, e.getMessage());
            return null;
        }
    }

    // ---------- Google Books ----------
    private IsbnView fromGoogleBooks(String isbn) {
        try {
            String url = "https://www.googleapis.com/books/v1/volumes?q=isbn:" + isbn;
            JsonNode root = getJson(url);
            if (root == null) return null;
            JsonNode items = root.get("items");
            if (items == null || !items.isArray() || items.isEmpty()) return null;
            JsonNode info = items.get(0).get("volumeInfo");
            if (info == null || !info.hasNonNull("title")) return null;

            String title = text(info, "title");
            String subtitle = text(info, "subtitle");
            if (subtitle != null && !subtitle.isBlank()) title = title + "：" + subtitle;

            String cover = text(info.get("imageLinks"), "thumbnail");
            if (cover != null) cover = cover.replaceFirst("^http://", "https://");

            BigDecimal origPrice = null;
            JsonNode listPrice = items.get(0).path("saleInfo").path("listPrice");
            if (listPrice.hasNonNull("amount")
                    && "CNY".equals(text(listPrice, "currencyCode"))) {
                origPrice = listPrice.get("amount").decimalValue();
            }
            return found(isbn, title,
                    joinTextArray(info.get("authors")),
                    text(info, "publisher"),
                    null, origPrice, cover,
                    "Google Books");
        } catch (Exception e) {
            log.debug("Google Books 查询失败 isbn={}: {}", isbn, e.getMessage());
            return null;
        }
    }

    // ---------- 本地字典 ----------
    private IsbnView fromLocal(String isbn) {
        LocalBook b = catalog.get(isbn);
        if (b == null) return null;
        return found(isbn, b.title(), b.author(), b.publisher(),
                b.edition(), b.origPrice(), null, "本地教材库");
    }

    // ---------- 平台已发布书籍（沉淀） ----------
    private IsbnView fromPublished(String isbn) {
        try {
            Book b = books.findFirstByIsbnAndStatusNotOrderByIdDesc(isbn, "DELETED").orElse(null);
            if (b == null || b.getTitle() == null) return null;
            return found(isbn, b.getTitle(), b.getAuthor(), null,
                    b.getEdition(), b.getOrigPrice(),
                    b.getImageUrls().isEmpty() ? null : b.getImageUrls().get(0),
                    "平台已发布书籍");
        } catch (Exception e) {
            log.debug("已发布书籍查询失败 isbn={}: {}", isbn, e.getMessage());
            return null;
        }
    }

    // ---------- 外部源并行 ----------
    private IsbnView fromExternal(String isbn) {
        CompletableFuture<IsbnView> ol = CompletableFuture.supplyAsync(() -> fromOpenLibrary(isbn));
        CompletableFuture<IsbnView> gb = CompletableFuture.supplyAsync(() -> fromGoogleBooks(isbn));
        try {
            IsbnView r = ol.get(1500, TimeUnit.MILLISECONDS);
            if (r != null) return r;
        } catch (Exception ignored) { }
        try {
            return gb.get(300, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** 加载 classpath isbn-catalog.tsv（ISBN\t书名\t作者\t出版社\t版次\t原价），失败用内置兜底。 */
    private Map<String, LocalBook> loadCatalog() {
        Map<String, LocalBook> map = new HashMap<>(LOCAL);
        try (InputStream in = getClass().getResourceAsStream("/isbn-catalog.tsv")) {
            if (in == null) return map;
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.split("\t", -1);
                if (f.length < 2) continue;
                String isbn = normalizeIsbn(f[0].trim());
                if (isbn == null || f[1].isBlank()) continue;
                BigDecimal price = null;
                if (f.length > 5 && !f[5].isBlank()) {
                    try { price = new BigDecimal(f[5].trim()); } catch (Exception ignored) { }
                }
                map.put(isbn, new LocalBook(f[1].trim(),
                        f.length > 2 && !f[2].isBlank() ? f[2].trim() : null,
                        f.length > 3 && !f[3].isBlank() ? f[3].trim() : null,
                        f.length > 4 && !f[4].isBlank() ? f[4].trim() : null,
                        price));
            }
            log.info("ISBN 本地教材库加载 {} 本", map.size());
        } catch (Exception e) {
            log.warn("ISBN 本地教材库加载失败，用内置兜底: {}", e.getMessage());
        }
        return map;
    }

    // ---------- 工具 ----------
    private JsonNode getJson(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", "secondhand-books/1.0")
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
            return null;
        }
        return mapper.readTree(resp.body());
    }

    private static String text(JsonNode node, String field) {
        if (node == null) return null;
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    /** OpenLibrary 的 authors/publishers 是 [{name: ...}] 结构。 */
    private static String joinNames(JsonNode array) {
        if (array == null || !array.isArray() || array.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (JsonNode item : array) {
            String name = text(item, "name");
            if (name == null || name.isBlank()) continue;
            if (!sb.isEmpty()) sb.append("、");
            sb.append(name);
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    /** Google Books 的 authors 是纯字符串数组。 */
    private static String joinTextArray(JsonNode array) {
        if (array == null || !array.isArray() || array.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (JsonNode item : array) {
            String name = item.asText();
            if (name == null || name.isBlank()) continue;
            if (!sb.isEmpty()) sb.append("、");
            sb.append(name);
        }
        return sb.isEmpty() ? null : sb.toString();
    }
}
