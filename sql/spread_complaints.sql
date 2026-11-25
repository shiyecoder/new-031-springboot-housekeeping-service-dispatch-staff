-- ---------------------------------------------------------------------------
-- 演示投诉数据摊平：把投诉挂到近 6 个月分散的已完成订单上。
-- 原来 12 条投诉全堆在 10 月，「本月投诉率」会到 44%，与真实经营不符。
-- 由 tools/spread_complaints.py 生成，重复导入结果一致。
-- ---------------------------------------------------------------------------
UPDATE `complaint` SET `order_id` = 7, `customer_id` = 302, `housekeeper_id` = 4, `create_time` = '2026-05-02 10:15:00', `handle_time` = NULL WHERE `id` = 1;
UPDATE `complaint` SET `order_id` = 6, `customer_id` = 312, `housekeeper_id` = 24, `create_time` = '2026-05-16 10:15:00', `handle_time` = NULL WHERE `id` = 2;
UPDATE `complaint` SET `order_id` = 18, `customer_id` = 310, `housekeeper_id` = 10, `create_time` = '2026-06-10 10:15:00', `handle_time` = NULL WHERE `id` = 3;
UPDATE `complaint` SET `order_id` = 20, `customer_id` = 302, `housekeeper_id` = 18, `create_time` = '2026-06-20 10:15:00', `handle_time` = NULL WHERE `id` = 4;
UPDATE `complaint` SET `order_id` = 37, `customer_id` = 308, `housekeeper_id` = 22, `create_time` = '2026-07-11 10:15:00', `handle_time` = NULL WHERE `id` = 5;
UPDATE `complaint` SET `order_id` = 49, `customer_id` = 305, `housekeeper_id` = 7, `create_time` = '2026-08-03 10:15:00', `handle_time` = '2026-08-04 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 6;
UPDATE `complaint` SET `order_id` = 58, `customer_id` = 311, `housekeeper_id` = 19, `create_time` = '2026-08-10 10:15:00', `handle_time` = '2026-08-11 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 7;
UPDATE `complaint` SET `order_id` = 73, `customer_id` = 311, `housekeeper_id` = 13, `create_time` = '2026-09-06 10:15:00', `handle_time` = '2026-09-07 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 8;
UPDATE `complaint` SET `order_id` = 80, `customer_id` = 301, `housekeeper_id` = 17, `create_time` = '2026-09-10 10:15:00', `handle_time` = '2026-09-11 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 9;
UPDATE `complaint` SET `order_id` = 85, `customer_id` = 306, `housekeeper_id` = 20, `create_time` = '2026-10-02 10:15:00', `handle_time` = '2026-10-03 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 10;
UPDATE `complaint` SET `order_id` = 99, `customer_id` = 310, `housekeeper_id` = 4, `create_time` = '2026-10-10 10:15:00', `handle_time` = '2026-10-11 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 11;
UPDATE `complaint` SET `order_id` = 81, `customer_id` = 310, `housekeeper_id` = 4, `create_time` = '2026-10-22 10:15:00', `handle_time` = '2026-10-23 10:15:00', `result` = CONCAT('[已扣分] ', COALESCE(NULLIF(`result`, ''), '投诉成立，已扣除阿姨 10 分信用')) WHERE `id` = 12;
