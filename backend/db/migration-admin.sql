-- ============================================================
-- 已有数据库升级：管理员角色/账号状态 + 操作审计表（v5）
-- 新装不用跑这个，schema.sql 已包含；老库执行一次即可：
--   mysql -u root -p secondhand_books < db/migration-admin.sql
-- 注意：如果还没跑过 migration-oss-images.sql（图片两列），先跑那个，
-- 否则后端启动会报 missing column [image_url1]。
-- 本脚本只能跑一次，重复跑会报 Duplicate column，属正常，说明已升级。
-- ============================================================
USE secondhand_books;

ALTER TABLE app_user
  ADD COLUMN role       VARCHAR(20) NOT NULL DEFAULT 'USER'
    COMMENT 'USER普通用户/ADMIN管理员' AFTER credit,
  ADD COLUMN status     VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
    COMMENT 'ACTIVE正常/DISABLED禁用/DELETED已删除(软删除)' AFTER role,
  ADD COLUMN deleted_at DATETIME NULL COMMENT '管理员删除时间' AFTER status;

CREATE TABLE IF NOT EXISTS admin_audit_log (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  admin_id    BIGINT       NOT NULL,
  admin_email VARCHAR(128) NOT NULL,
  action      VARCHAR(30)  NOT NULL COMMENT 'DELETE_BOOK/OFFLINE_BOOK/DISABLE_USER/ENABLE_USER/DELETE_USER',
  target_type VARCHAR(20)  NOT NULL COMMENT 'BOOK/USER',
  target_id   BIGINT       NOT NULL,
  detail      VARCHAR(500) NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_audit_admin (admin_id, id),
  KEY idx_audit_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='管理员操作审计';

-- 管理员账号不用手动建：后端启动时自动初始化（见 README「管理员后台」）。
