-- 订单表
CREATE TABLE IF NOT EXISTS order_info (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no   VARCHAR(64)    NOT NULL UNIQUE COMMENT '订单号（全局唯一）',
    product_id VARCHAR(64)    NOT NULL COMMENT '商品ID',
    count      INT            NOT NULL COMMENT '购买数量',
    amount     DECIMAL(10, 2) NOT NULL COMMENT '订单金额',
    status     INT            NOT NULL DEFAULT 0 COMMENT '0-创建中 1-已支付 2-已取消'
);

-- 库存表
CREATE TABLE IF NOT EXISTS stock (
    product_id  VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '商品ID',
    stock_count INT         NOT NULL DEFAULT 0 COMMENT '剩余库存'
);

-- 库存扣减去重日志表（幂等性保证）
CREATE TABLE IF NOT EXISTS stock_deduction_log (
    unique_key  VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '业务唯一ID（订单号）',
    create_time DATETIME    DEFAULT CURRENT_TIMESTAMP
);

-- 初始化测试库存数据
MERGE INTO stock (product_id, stock_count) KEY (product_id)
VALUES ('prod_001', 100),
       ('prod_002', 50);
