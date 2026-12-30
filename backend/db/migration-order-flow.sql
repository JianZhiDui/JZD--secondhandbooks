-- v6 交易流程：订单状态改名（老库执行一次；新库 schema.sql 已是新状态，不用跑）
-- PENDING(待卖家确认) -> NEGOTIATING(待协商)；CONFIRMED(已约面交) -> MEETING(待面交)
-- trade_place/trade_time 列 v5 已有，无需加列。
USE secondhand_books;
UPDATE trade_order SET status = 'NEGOTIATING' WHERE status = 'PENDING';
UPDATE trade_order SET status = 'MEETING' WHERE status = 'CONFIRMED';
ALTER TABLE trade_order
  ALTER COLUMN status SET DEFAULT 'NEGOTIATING';
