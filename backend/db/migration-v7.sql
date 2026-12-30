-- ============================================================
-- v7 升级脚本：已有数据库执行（新装不用跑，schema.sql 已包含全部）
--   mysql -u root -p secondhand_books < db/migration-v7.sql
--
-- 内容：
--   1. app_user 加 avatar_url，book 加 edition/defect（幂等，可重复跑）
--   2. 新建 favorite / wishlist / browse_history / report 四张表
--   3. book.isbn 规范化（去连字符/空格），保证同 ISBN 比价与愿望单匹配
--   4. 清理 5 个演示账号及其书籍/订单/消息/评价等数据（见文末清理段）
--
-- ⚠️ 部署前务必先备份，清理段删除不可恢复：
--   mysqldump -u root -p secondhand_books > backup-before-v7.sql
-- 订单 48 小时超时不加列：按 trade_order.created_at + 48 小时计算，
-- 本脚本无需处理订单表结构。
-- ============================================================
USE secondhand_books;

-- ------------------------------------------------------------
-- 1. 加列（information_schema 判断，重复执行不会报 Duplicate column）
-- ------------------------------------------------------------
SET @exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'app_user'
    AND COLUMN_NAME = 'avatar_url');
SET @sql = IF(@exists = 0,
  'ALTER TABLE app_user ADD COLUMN avatar_url VARCHAR(1000) NULL COMMENT ''头像图片URL（阿里云OSS公网地址）'' AFTER dorm',
  'SELECT ''app_user.avatar_url 已存在，跳过'' AS note');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'book'
    AND COLUMN_NAME = 'edition');
SET @sql = IF(@exists = 0,
  'ALTER TABLE book ADD COLUMN edition VARCHAR(50) NULL COMMENT ''版次，如第七版（v7发布必填，旧数据可空）'' AFTER description',
  'SELECT ''book.edition 已存在，跳过'' AS note');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'book'
    AND COLUMN_NAME = 'defect');
SET @sql = IF(@exists = 0,
  'ALTER TABLE book ADD COLUMN defect VARCHAR(500) NULL COMMENT ''瑕疵说明（v7发布必填，旧数据可空）'' AFTER edition',
  'SELECT ''book.defect 已存在，跳过'' AS note');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- book.isbn 索引（比价/愿望单匹配用），同样幂等
SET @exists = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'book'
    AND INDEX_NAME = 'idx_book_isbn');
SET @sql = IF(@exists = 0,
  'ALTER TABLE book ADD KEY idx_book_isbn (isbn, status)',
  'SELECT ''book.idx_book_isbn 已存在，跳过'' AS note');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- 2. 新表（IF NOT EXISTS，重复执行安全）
-- ------------------------------------------------------------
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

-- ------------------------------------------------------------
-- 3. ISBN 规范化：老数据可能带连字符，统一成纯数字/X，
--    与后端发布时写入的格式一致（比价/愿望单按等值匹配）
-- ------------------------------------------------------------
UPDATE book
SET isbn = UPPER(REPLACE(REPLACE(isbn, '-', ''), ' ', ''))
WHERE isbn IS NOT NULL AND isbn <> '';

-- ------------------------------------------------------------
-- 4. 清理演示数据（⚠️ 不可恢复，执行前确认已备份！）
--
-- 只删除以下 5 个演示邮箱的账号，及其发布的书、参与的订单/消息/评价：
--   demo@qq.com / azhe@qq.com / mia@qq.com / xiaoyu@qq.com / daliu@qq.com
-- 注意：真实用户若与演示账号产生过订单/评价/聊天，
--       那些关联行也会一并删除（外键约束要求），其余数据不受影响。
-- 若某个演示邮箱已被真实用户注册使用，请先删掉本段对应邮箱再执行。
-- 按外键依赖顺序删除；重复执行第二次不会再删任何数据。
-- ------------------------------------------------------------
START TRANSACTION;

-- 4.1 评价：演示用户写的/收到的，或演示订单的评价
DELETE FROM review
WHERE reviewer_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR reviewee_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR order_id IN (SELECT id FROM trade_order
        WHERE buyer_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
           OR seller_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
           OR book_id IN (SELECT id FROM book
                WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
                        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))));

-- 4.2 站内消息：演示用户发送或接收的
DELETE FROM message
WHERE sender_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR receiver_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'));

-- 4.3 收藏/浏览历史：演示用户的，或收藏/浏览了演示书籍的
DELETE FROM favorite
WHERE user_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR book_id IN (SELECT id FROM book
        WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com')));

DELETE FROM browse_history
WHERE user_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR book_id IN (SELECT id FROM book
        WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com')));

-- 4.4 愿望单：演示用户的
DELETE FROM wishlist
WHERE user_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'));

-- 4.5 举报：演示用户举报的/被举报的（用户或其书籍）；处理人是演示账号的置空
DELETE FROM report
WHERE reporter_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR (target_type = 'USER' AND target_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com')))
   OR (target_type = 'BOOK' AND target_id IN (SELECT id FROM book
        WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))));

UPDATE report SET handled_by = NULL
WHERE handled_by IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'));

-- 4.6 订单：演示用户参与的，或买的是演示书籍的
DELETE FROM trade_order
WHERE buyer_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR seller_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'))
   OR book_id IN (SELECT id FROM book
        WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
                ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com')));

-- 4.7 书籍：演示用户发布的（含 12 本预置教材）
DELETE FROM book
WHERE seller_id IN (SELECT id FROM app_user WHERE email IN
        ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com'));

-- 4.8 验证码残留
DELETE FROM verification_code
WHERE email IN ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com');

-- 4.9 演示账号本身
DELETE FROM app_user
WHERE email IN ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com');

COMMIT;

-- 验证（可选，手动跑）：应返回 0 行
-- SELECT id, email, nickname FROM app_user
-- WHERE email IN ('demo@qq.com','azhe@qq.com','mia@qq.com','xiaoyu@qq.com','daliu@qq.com');
