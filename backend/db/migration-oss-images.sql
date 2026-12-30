-- ============================================================
-- 已有数据库升级：给 book 表加图片 URL 两列（阿里云 OSS）
-- 新装不用跑这个，schema.sql 已包含；老库执行一次即可：
--   mysql -u root -p secondhand_books < db/migration-oss-images.sql
-- ============================================================
USE secondhand_books;

ALTER TABLE book
  ADD COLUMN image_url1 VARCHAR(1000) NULL COMMENT '书籍实拍图1（阿里云OSS公网URL）' AFTER description,
  ADD COLUMN image_url2 VARCHAR(1000) NULL COMMENT '书籍实拍图2（阿里云OSS公网URL）' AFTER image_url1;
