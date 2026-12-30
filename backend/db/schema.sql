-- ============================================================
-- 书香校园 · MySQL 8 建表脚本（正式版）
-- 用法：mysql -u root -p < db/schema.sql
-- ============================================================
CREATE DATABASE IF NOT EXISTS secondhand_books
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE secondhand_books;

-- 用户：QQ 邮箱登录，密码存 BCrypt 哈希，绝不存明文
CREATE TABLE IF NOT EXISTS app_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  email         VARCHAR(128) NOT NULL COMMENT 'QQ邮箱，登录账号',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt哈希',
  nickname      VARCHAR(50)  NOT NULL,
  major         VARCHAR(50)  NULL COMMENT '专业，课表匹配用',
  grade         INT          NULL COMMENT '年级 1-4',
  dorm          VARCHAR(50)  NULL COMMENT '宿舍楼，面交参考',
  avatar_url    VARCHAR(1000) NULL COMMENT '头像图片URL（阿里云OSS公网地址）',
  credit        INT          NOT NULL DEFAULT 100 COMMENT '信用分',
  role          VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER普通用户/ADMIN管理员',
  status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE正常/DISABLED禁用/DELETED已删除(软删除)',
  deleted_at    DATETIME     NULL COMMENT '管理员删除时间',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

-- 邮箱验证码：存哈希、过期时间、是否已用；同邮箱 60 秒内只能发一次（代码校验）
CREATE TABLE IF NOT EXISTS verification_code (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  email      VARCHAR(128) NOT NULL,
  code_hash  VARCHAR(64)  NOT NULL COMMENT '验证码SHA-256哈希',
  purpose    VARCHAR(20)  NOT NULL DEFAULT 'REGISTER',
  expires_at DATETIME     NOT NULL,
  used       TINYINT(1)   NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_vc_email (email, purpose, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='邮箱验证码';

-- 二手书
CREATE TABLE IF NOT EXISTS book (
  id          BIGINT        NOT NULL AUTO_INCREMENT,
  title       VARCHAR(200)  NOT NULL,
  author      VARCHAR(100)  NULL,
  isbn        VARCHAR(20)   NULL,
  category    VARCHAR(30)   NULL COMMENT '数学/计算机/外语/思政/专业课',
  price       DECIMAL(10,2) NOT NULL COMMENT '售价',
  orig_price  DECIMAL(10,2) NULL COMMENT '原价，估价用',
  `condition` VARCHAR(20)   NULL COMMENT '九五新/九成新/八成新/七成新',
  course      VARCHAR(100)  NULL COMMENT '对应课程',
  major       VARCHAR(50)   NULL COMMENT '适用专业（课表匹配）',
  semester    INT           NULL COMMENT '适用学期 1-8',
  trade_place VARCHAR(100)  NULL COMMENT '面交地点',
  description VARCHAR(500)  NULL,
  edition     VARCHAR(50)   NULL COMMENT '版次，如第七版（v7发布必填，旧数据可空）',
  defect      VARCHAR(500)  NULL COMMENT '瑕疵说明（v7发布必填，旧数据可空）',
  image_url1  VARCHAR(1000) NULL COMMENT '书籍实拍图1（阿里云OSS公网URL）',
  image_url2  VARCHAR(1000) NULL COMMENT '书籍实拍图2（阿里云OSS公网URL）',
  status      VARCHAR(20)   NOT NULL DEFAULT 'ON_SALE' COMMENT 'ON_SALE/RESERVED/SOLD/OFFLINE/DELETED(管理员删除)',
  seller_id   BIGINT        NOT NULL,
  created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_book_status (status, id),
  KEY idx_book_timetable (major, semester, status),
  KEY idx_book_seller (seller_id),
  KEY idx_book_isbn (isbn, status),
  CONSTRAINT fk_book_seller FOREIGN KEY (seller_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='二手书';

-- 订单：下单锁定书籍，面交完成才算成交
CREATE TABLE IF NOT EXISTS trade_order (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  book_id     BIGINT       NOT NULL,
  buyer_id    BIGINT       NOT NULL,
  seller_id   BIGINT       NOT NULL,
  status      VARCHAR(20)  NOT NULL DEFAULT 'NEGOTIATING' COMMENT 'NEGOTIATING待协商/MEETING待面交/DONE已完成/CANCELLED已取消',
  trade_place VARCHAR(100) NULL,
  trade_time  VARCHAR(50)  NULL COMMENT '约定面交时间（文本，如 周五18:00）',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_order_buyer (buyer_id, id),
  KEY idx_order_seller (seller_id, id),
  CONSTRAINT fk_order_book   FOREIGN KEY (book_id)   REFERENCES book(id),
  CONSTRAINT fk_order_buyer  FOREIGN KEY (buyer_id)  REFERENCES app_user(id),
  CONSTRAINT fk_order_seller FOREIGN KEY (seller_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单';

-- 站内聊天
CREATE TABLE IF NOT EXISTS message (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  sender_id   BIGINT       NOT NULL,
  receiver_id BIGINT       NOT NULL,
  book_id     BIGINT       NULL COMMENT '聊的是哪本书，可空',
  content     VARCHAR(1000) NOT NULL,
  is_read     TINYINT(1)   NOT NULL DEFAULT 0,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_msg_pair (sender_id, receiver_id, id),
  KEY idx_msg_unread (receiver_id, is_read),
  CONSTRAINT fk_msg_sender   FOREIGN KEY (sender_id)   REFERENCES app_user(id),
  CONSTRAINT fk_msg_receiver FOREIGN KEY (receiver_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息';

-- 评价：一笔完成订单双方各评一次，评分影响信用分
CREATE TABLE IF NOT EXISTS review (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  order_id    BIGINT       NOT NULL,
  reviewer_id BIGINT       NOT NULL,
  reviewee_id BIGINT       NOT NULL,
  rating      INT          NOT NULL COMMENT '1-5星',
  content     VARCHAR(500) NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_review_order_reviewer (order_id, reviewer_id),
  KEY idx_review_reviewee (reviewee_id, id),
  CONSTRAINT fk_review_order    FOREIGN KEY (order_id)    REFERENCES trade_order(id),
  CONSTRAINT fk_review_reviewer FOREIGN KEY (reviewer_id) REFERENCES app_user(id),
  CONSTRAINT fk_review_reviewee FOREIGN KEY (reviewee_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价';

-- 管理员操作审计：删书/下架/禁用/删除用户都留痕
CREATE TABLE IF NOT EXISTS admin_audit_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  admin_id    BIGINT       NOT NULL,
  admin_email VARCHAR(128) NOT NULL,
  action      VARCHAR(30)  NOT NULL COMMENT 'DELETE_BOOK/OFFLINE_BOOK/DISABLE_USER/ENABLE_USER/DELETE_USER/RESOLVE_REPORT/DISMISS_REPORT',
  target_type VARCHAR(20)  NOT NULL COMMENT 'BOOK/USER/REPORT',
  target_id   BIGINT       NOT NULL,
  detail      VARCHAR(500) NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_audit_admin (admin_id, id),
  KEY idx_audit_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员操作审计';

-- ============================================================
-- v7 新增：收藏 / 愿望单 / 浏览历史 / 举报
-- 订单 48 小时超时不加列：按 trade_order.created_at + 48 小时计算。
-- ============================================================

-- 收藏：同一用户同一本书只能收藏一次
CREATE TABLE IF NOT EXISTS favorite (
  id         BIGINT   NOT NULL AUTO_INCREMENT,
  user_id    BIGINT   NOT NULL,
  book_id    BIGINT   NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_favorite_user_book (user_id, book_id),
  KEY idx_favorite_user (user_id, id),
  CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES app_user(id),
  CONSTRAINT fk_favorite_book FOREIGN KEY (book_id) REFERENCES book(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收藏';

-- 愿望单（求购）：isbn/title/keyword 至少一项（代码校验）
CREATE TABLE IF NOT EXISTS wishlist (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       NOT NULL,
  isbn       VARCHAR(32)  NULL,
  title      VARCHAR(200) NULL COMMENT '想要的书名',
  keyword    VARCHAR(100) NULL COMMENT '书名关键词',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_wishlist_user (user_id, id),
  KEY idx_wishlist_isbn (isbn),
  CONSTRAINT fk_wishlist_user FOREIGN KEY (user_id) REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='愿望单';

-- 浏览历史：同一用户同一本书只保留一条，刷新 viewed_at
CREATE TABLE IF NOT EXISTS browse_history (
  id        BIGINT   NOT NULL AUTO_INCREMENT,
  user_id   BIGINT   NOT NULL,
  book_id   BIGINT   NOT NULL,
  viewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_history_user_book (user_id, book_id),
  KEY idx_history_user (user_id, viewed_at),
  CONSTRAINT fk_history_user FOREIGN KEY (user_id) REFERENCES app_user(id),
  CONSTRAINT fk_history_book FOREIGN KEY (book_id) REFERENCES book(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='浏览历史';

-- 举报：target_type=BOOK/USER，target_id 为对应 id（多态，不建外键）
CREATE TABLE IF NOT EXISTS report (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  reporter_id BIGINT       NOT NULL,
  target_type VARCHAR(10)  NOT NULL COMMENT 'BOOK举报发布/USER举报用户',
  target_id   BIGINT       NOT NULL,
  reason      VARCHAR(100) NOT NULL COMMENT '举报原因',
  detail      VARCHAR(1000) NULL COMMENT '补充说明',
  status      VARCHAR(20)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待处理/RESOLVED已处理/DISMISSED已驳回',
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  handled_by  BIGINT       NULL COMMENT '处理管理员用户id',
  handled_at  DATETIME     NULL,
  PRIMARY KEY (id),
  KEY idx_report_status (status, id),
  KEY idx_report_target (target_type, target_id),
  CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES app_user(id),
  CONSTRAINT fk_report_handler  FOREIGN KEY (handled_by)  REFERENCES app_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='举报';
