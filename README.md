# 书香校园 · 校园二手教材交易平台

解决期末卖书、开学买书时群里刷屏找不到、价格乱的问题。
新颖点：**课表匹配推荐**（选专业+学期自动推荐本学期教材）+ **自动估价**（原价×成色×年限给价格区间）。

## 功能

- **QQ 邮箱注册登录**：邮箱验证码注册（JavaMail 走 QQ SMTP）、密码 BCrypt 加密、JWT 令牌（72 小时）
- **发布 / 搜索筛选 / 分类 / 排序**，发布时自动估价；可传最多 2 张实拍图到阿里云 OSS（见下）
- **课表匹配**：专业+学期推荐本学期教材
- **下单面交（v6 流程）**：A 发布 → B 下单锁定（待协商，自动进聊天）→
  双方聊天协商地点时间并填进订单（待面交，双方可见）→ 面交后 **B 点确认收货**
  才完成（已完成）→ 之后才能评价。卖家不能单方面完成（接口 403），
  卖家只有提醒/取消；任一方取消未完成订单，书籍恢复在售
- **站内聊天**：会话列表、未读角标、关联书籍
- **评价信用分**：完成订单双方互评，5 星 +2 … 1 星 -5，钳制 0-120
- **个人中心（v7）**：头像上传（OSS）/ 资料编辑（专业字典按学院分组可搜索+其他手填）/
  我的发布/买到/卖出/收藏/浏览历史/愿望单/评价/修改密码；卖家公开主页（信用/成交/在售/评价）
- **v7 优化**：登录注册分开互跳、注册勾选协议、页脚免责声明+协议/隐私入口、
  发布必填作者/原价/版次/品相/瑕疵/至少1图且售价不高于原价不超1000、
  ISBN 输入自动填（v8：本地教材库上百本优先秒回→平台已发布书籍沉淀→OpenLibrary/Google Books 并行短超时，输满 13 位自动触发，查不到短时缓存并提示手填）、
  同 ISBN 比价、愿望单到货站内提醒、品相五档图示、举报+管理员处理、
  聊天防诈骗关键词警告、订单 48 小时超时自动取消释放书籍
- **管理员后台**：删违规发布、下架、禁用/删除用户、操作审计日志（见下）
- **v10**：发布成功后自动清空发布表单全部字段、图片与 ISBN/估价状态，下一本不带出旧内容
- **v11**：搜索框清空自动返回主页全列表；弹窗顺滑过渡，发布成功打勾动画后回首页高亮新书；线上含标注可删的测试书
- **手机端优化**：底部导航（首页/发布/消息/管理/我的）、单列大图卡片、
  筛选横滑、发布单列大预览、全屏聊天输入固定底部

## 目录

```
secondhand-books/
├── frontend/index.html        # 前端（奶油清新+校园插画风，已接真实后端接口）
├── backend/                   # Java 17 + Spring Boot 3.2.5
│   ├── pom.xml
│   ├── db/schema.sql          # MySQL 8 建表脚本
│   └── src/main/
│       ├── java/com/campus/books/
│       │   ├── controller/    # Auth/Book/Order/Message/Review
│       │   ├── service/       # Auth/Mail/Book/Order/Message/Review/Valuation
│       │   ├── security/      # JwtService + AuthInterceptor
│       │   ├── dto/           # 请求/响应 DTO（实体不直接出接口）
│       │   ├── entity/        # User/Book/Order/Message/Review/VerificationCode
│       │   ├── repository/    # JPA Repository
│       │   └── config/        # Web/异常处理/演示数据初始化
│       └── resources/
│           ├── application.yml        # 正式版：MySQL + QQ SMTP（环境变量）
│           └── application-demo.yml   # 演示版：H2 内存库 + 验证码不真发
└── shots-v2/                  # 桌面/手机全流程截图
```

## 前端（已接真实后端）

先启动后端，再用浏览器打开 `frontend/index.html`。
页面启动会探活 `GET /api/health`：

- **后端在跑**：横幅显示「已连接真实后端」，注册进 MySQL、
  验证码真发 QQ 邮箱（后端演示发信模式时验证码显示在页面上并标注）、
  发布/下单/聊天/评价/个人中心全部走接口，token 存浏览器。
- **后端没启动**：横幅明确提示「后端未启动」并进入离线演示模式
  （本地数据、卖家自动回复，不进数据库），启动后端后点「重新连接」。

接口地址默认 `http://localhost:8080`；换地址用
`index.html?api=http://服务器地址:8080` 打开一次即可记住；
页面部署在服务器域名下时默认同源（Nginx 反代 `/api/`）。
v7 起不再预置演示账号/预置书籍，登录页不展示任何账号密码；请注册自己的 QQ 邮箱账号使用。
聊天和未读角标 4 秒轮询刷新。

## 后端本地运行

需要 JDK 17+ 和 Maven 3.9+。

演示模式（H2 内存库零配置，验证码接口返回 demoCode）：

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

正式模式（MySQL）：先建库建表，再设环境变量启动：

```bash
mysql -u root -p < db/schema.sql
export DB_USERNAME=books DB_PASSWORD='你的密码'
export MAIL_USERNAME='你的QQ@qq.com' MAIL_PASSWORD='QQ邮箱授权码'
export JWT_SECRET='至少32字符的随机串'
mvn spring-boot:run
```

首次启动只初始化管理员账号，不再写入演示账号和预置教材（v7）。
老库升级跑 `db/migration-v7.sql`（先备份）：加头像/版次/瑕疵列、
收藏/愿望单/浏览历史/举报四张表，并清理 5 个旧演示账号及其数据。

### QQ 邮箱授权码怎么拿

QQ 邮箱网页版 → 设置 → 账户 → POP3/SMTP 服务 → 开启 →
按提示发短信 → 生成授权码。`MAIL_PASSWORD` 填授权码，不是 QQ 密码。
SMTP：`smtp.qq.com:465`（SSL），已在 application.yml 配好。

## 接口一览

| 接口 | 说明 | 登录 |
|---|---|---|
| GET /api/health | 健康检查（前端探活，含演示发信/OSS 是否配置） | 否 |
| POST /api/uploads/book-image | 上传一张书籍图到阿里云 OSS（multipart，jpg/png/webp ≤10MB） | 是 |
| POST /api/auth/send-code | 发送注册验证码（60 秒限频，5 分钟过期） | 否 |
| POST /api/auth/register | QQ邮箱+验证码+密码注册，返回 JWT | 否 |
| POST /api/auth/login | 邮箱密码登录，返回 JWT | 否 |
| GET /api/auth/me · PUT /api/auth/profile | 当前用户 / 改资料 | 是 |
| GET /api/books?category&keyword&minPrice&maxPrice | 在售搜索筛选 | 否 |
| GET /api/books/{id} | 详情 | 否 |
| GET /api/books/timetable?major&semester | 课表匹配 | 否 |
| GET /api/books/valuation?origPrice&condition&years | 自动估价 | 否 |
| GET /api/books/mine · POST /api/books | 我的发布 / 发布 | 是 |
| PUT /api/books/{id} · POST /api/books/{id}/offline|online | 修改 / 上下架 | 是 |
| POST /api/orders | 下单（锁定书籍） | 是 |
| GET /api/orders/mine/buys · /mine/sells | 我买到的 / 我卖出的 | 是 |
| PUT /api/orders/{id}/meeting | 填/改面交地点时间，进待面交（任一方） | 是 |
| POST /api/orders/{id}/confirm-receipt | 买家确认收货完成交易（卖家 403） | 买家 |
| POST /api/orders/{id}/remind · /cancel | 提醒对方 / 取消恢复在售 | 是 |
| POST /api/messages | 发消息 | 是 |
| GET /api/messages/conversations · /with/{peerId} · /unread-count | 会话/记录/未读 | 是 |
| POST /api/reviews · GET /api/reviews/user/{id} | 评价 / 某人收到的评价 | 是/否 |
| PUT /api/auth/password | 修改密码（原密码+新密码） | 是 |
| GET /api/admin/books?keyword&status | 管理员查全部书籍 | 管理员 |
| POST /api/admin/books/{id}/offline · DELETE /api/admin/books/{id} | 下架 / 删除发布 | 管理员 |
| GET /api/admin/users?keyword&status | 管理员查用户 | 管理员 |
| POST /api/admin/users/{id}/disable\|enable · DELETE /api/admin/users/{id} | 禁用/解禁/删除用户 | 管理员 |
| GET /api/admin/audit-logs | 管理操作审计记录 | 管理员 |
| GET /api/majors | 专业字典（按学院分组） | 否 |
| GET /api/books/isbn/{isbn} · GET /api/books/{id}/compare | ISBN 自动填 / 同 ISBN 比价 | 否 |
| POST /api/favorites/{bookId}/toggle · GET /api/favorites | 收藏切换 / 我的收藏 | 是 |
| POST /api/history/{bookId} · GET /api/history | 记浏览 / 浏览历史 | 是 |
| GET/POST /api/wishlist · DELETE /api/wishlist/{id} | 愿望单（到货站内提醒） | 是 |
| GET /api/users/{id}/profile | 卖家公开主页 | 是 |
| POST /api/uploads/avatar | 上传头像到 OSS | 是 |
| POST /api/reports | 举报书籍/用户 | 是 |
| GET /api/admin/reports · POST /api/admin/reports/{id}/resolve\|dismiss | 管理员处理举报 | 管理员 |

统一错误格式 `{"error":"..."}`；未登录访问受保护接口返回 401，
普通用户调用管理员接口返回 403。

## 管理员后台

后端启动时自动初始化管理员账号：邮箱由环境变量 `ADMIN_EMAIL` 决定
（默认站长 QQ 邮箱，见 `application.yml` 的 `app.admin.email`），
**初始密码只以 BCrypt 哈希存在于代码中，明文由站长保管，
不写在 README/日志/仓库里**。用管理员邮箱+初始密码登录后，
顶栏（手机端底部导航）出现「🛡️ 管理后台」入口。

> ⚠️ **首次登录后请立即在个人中心修改管理员密码**（原密码填初始密码）。
> 改过之后重启后端不会被重置；忘记密码只能改数据库 `app_user.password_hash`。

管理功能（全部操作有确认弹窗并写 `admin_audit_log` 审计表）：

- **书籍管理**：按书名/作者/卖家邮箱搜索、按状态筛选；下架违规发布；
  删除发布（软删除：前台搜不到、详情打不开，未完成订单一并取消，
  订单行保留审计）。
- **用户管理**：按邮箱/昵称搜索；禁用（不能登录、旧 token 立即失效、
  其在售书籍一并下架）、解除禁用（书籍保持下架，用户自己重新上架）；
  删除用户（软删除：其发布删除、未完成订单取消、聊天清理、
  密码哈希随机化，订单/评价保留审计；同邮箱不能重新注册，
  如需恢复把数据库 `app_user.status` 改回 `ACTIVE` 并重置密码哈希）。
- **操作记录**：最近 100 条管理操作（谁、何时、对什么做了什么）。
- 不能禁用/删除自己，也不能动其他管理员；普通用户看不到入口，
  直接调 `/api/admin/**` 接口返回 403。

老数据库升级：依次各跑一次 `migration-oss-images.sql`（图片两列）、
`migration-admin.sql`（role/status/deleted_at + 审计表）、
`migration-order-flow.sql`（v6 订单状态）、`migration-v7.sql`（v7 头像/版次/瑕疵列+
收藏/愿望单/历史/举报表+清理旧演示数据，执行前先备份）。
新装直接用最新 `schema.sql` 即可，不用跑 migration。

## 部署到云服务器（2 核 2G）

以 Ubuntu 24.04 为例：

```bash
# 1. 装 JDK17 + MySQL8 + Nginx
sudo apt update
sudo apt install -y openjdk-17-jdk mysql-server nginx

# 2. 建库和专用账号（密码自己定）
sudo mysql -e "CREATE DATABASE secondhand_books CHARACTER SET utf8mb4;
  CREATE USER 'books'@'localhost' IDENTIFIED BY '你的强密码';
  GRANT ALL ON secondhand_books.* TO 'books'@'localhost'; FLUSH PRIVILEGES;"
mysql -u books -p secondhand_books < backend/db/schema.sql

# 3. 本地打包上传（或在服务器装 Maven 直接构建）
cd backend && mvn -DskipTests package   # 生成 target/secondhand-books-1.0.0.jar

# 4. 启动（2G 内存给 JVM 768M 足够）
export DB_USERNAME=books DB_PASSWORD='你的强密码'
export MAIL_USERNAME='你的QQ@qq.com' MAIL_PASSWORD='QQ邮箱授权码'
export JWT_SECRET='至少32字符的随机串'
nohup java -Xms256m -Xmx768m -jar target/secondhand-books-1.0.0.jar > app.log 2>&1 &
```

前端 `frontend/index.html` 放到 Nginx 站点目录，
Nginx 把 `/api/` 反向代理到 `127.0.0.1:8080`，其余静态文件直出。
长期运行建议写 systemd 服务（`Restart=always`），开机自启。

### 100 人同时在线会不会卡？

不会。本平台是典型增删改查：浏览/搜索是查 MySQL 索引，
下单/聊天是少量写入。2 核 2G 上 Spring Boot（Tomcat 200 线程）
+ MySQL（连接池 20）跑 100 人同时在线绰绰有余，
瓶颈通常是服务器带宽（图片）和 QQ SMTP 发信频率，不是 CPU/内存。
书籍图片走阿里云 OSS 对象存储，数据库只存 URL，不塞图片本体。

## 已知边界（如实标注）

- **本机无 Java 环境，后端未实际编译运行**；代码按 Spring Boot 3.2.5
  规范编写，首次在装有 JDK17+Maven 的机器上构建时如有报错，
  按报错微调即可（重点看依赖版本和 MySQL 连接）。
- 前端已接真实接口；后端未启动时自动离线演示并明确标注。
- 图片上传已接阿里云 OSS（需按上文配环境变量，未配置走本地演示兜底并标注）；
  无支付（同校面交付款，符合场景）、聊天为轮询式接口
  （无 WebSocket 实时推送，100 人规模够用）。

## 阿里云 OSS 图片上传

发布书籍可传最多 2 张实拍图（jpg/png/webp，单张 ≤10MB，预览可删），
图片存阿里云 OSS，数据库 `book.image_url1/image_url2` 只存公网 URL；
列表、详情、个人中心显示实拍图，没图显示默认色块封面。

### 开通步骤（用户本人操作，密钥不要发给任何人）

1. 阿里云控制台开通 **对象存储 OSS**（按量付费，开通本身不收费）。
2. 创建 **Bucket**：地域选离服务器近的（如华东 1 杭州），
   存储类型标准存储，读写权限选**公共读**（图片要能被同学直接打开；
   不要选公共读写）。
3. 创建 **RAM 子用户**只给这个 Bucket 的读写权限（不要用主账号
   AccessKey），生成 AccessKey ID / Secret 后自己保存。
4. 后端用环境变量注入（绝不要写进代码或提交仓库）：

```bash
export OSS_ENDPOINT='oss-cn-hangzhou.aliyuncs.com'   # 按 Bucket 地域改
export OSS_BUCKET='你的bucket名'
export OSS_ACCESS_KEY_ID='你的AccessKey ID'
export OSS_ACCESS_KEY_SECRET='你的AccessKey Secret'
# 可选：绑定自定义域名/CDN 后填，如 https://img.example.com
# export OSS_PUBLIC_BASE_URL='https://img.example.com'
mvn spring-boot:run
```

5. 验证：`GET /api/health` 返回 `"ossConfigured":true`；
   登录后发布带图书籍，列表应显示实拍图，
   MySQL `book` 表 `image_url1` 应为 OSS 公网地址。
6. 老数据库升级先跑一次：
   `mysql -u root -p secondhand_books < backend/db/migration-oss-images.sql`

### 费用提醒

OSS 按存储量 + 流量计费：学生小流量（几百张图）每月通常几毛到几块钱，
但要绑支付方式、超额会扣费。务必在阿里云费用中心设**预算提醒**，
Bucket 设生命周期规则清理无用文件；图片已设长缓存省流量。
不要把 AccessKey 发到聊天/截图/公开仓库，泄露立即在 RAM 控制台禁用重建。

### 未配置 OSS 时

上传接口返回 503 并明确提示；前端发布页标注「未配置 OSS」，
图片走**本地演示兜底**（压缩后只存浏览器本地，不进 MySQL、别人看不到），
书籍本身正常入库。配好环境变量重启后端后即真上传，无需改代码。
