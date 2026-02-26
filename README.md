# springboot-rocketmq-learn

RocketMQ **分布式事务消息**学习项目，演示"下单 + 库存扣减"跨服务最终一致性方案。

---

## 技术栈

| 组件 | 版本 |
|---|---|
| Spring Boot | 3.3.6 |
| rocketmq-spring-boot-starter | 2.3.1 |
| MyBatis Spring Boot Starter | 3.0.3 |
| H2 内嵌数据库 | runtime |
| Java | 17 |

---

## 核心概念：RocketMQ 事务消息两阶段提交

```
┌─────────────────────────────────────────────────────────────────────┐
│                        下单完整流程                                   │
│                                                                     │
│  HTTP POST /order/place                                             │
│       │                                                             │
│       ▼                                                             │
│  OrderService                                                       │
│  ① 发送【半消息】─────────────────► RocketMQ Broker                  │
│                                         │ 半消息对消费者不可见          │
│                                         │                           │
│       ◄────────── ② 回调 executeLocalTransaction ──────────────────  │
│  OrderTransactionListener                                           │
│  ③ 写 order_info 表                                                 │
│       │ 成功 → COMMIT ──────────────► Broker 将消息变为正式消息        │
│       │ 失败 → ROLLBACK ────────────► Broker 丢弃消息                │
│                                         │                           │
│                                         ▼ 消息投递                  │
│  StockConsumer                                                      │
│  ④ 写 stock_deduction_log（幂等去重）                                │
│  ⑤ UPDATE stock SET stock_count = stock_count - count               │
│     WHERE stock_count >= count（防超卖）                             │
│                                                                     │
│  【回查补偿】Broker 超时未收到 COMMIT/ROLLBACK →                       │
│  ⑥ 回调 checkLocalTransaction → 查 order_info 是否存在 → 补偿提交/回滚  │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 项目结构

```
src/main/java/com/xuan/it/
├── controller/
│   └── OrderController.java        # POST /order/place 入口
├── service/
│   └── OrderService.java           # 发送事务半消息
├── listener/
│   └── OrderTransactionListener.java  # 两阶段回调（executeLocal / check）
├── consumer/
│   └── StockConsumer.java          # 消费消息，幂等扣库存
├── entity/Order.java
├── dto/StockDecrDTO.java
└── mapper/
    ├── OrderMapper.java
    ├── StockMapper.java
    └── StockLogMapper.java

src/test/java/com/xuan/it/
├── listener/OrderTransactionListenerTest.java   # 4 个单元测试
├── consumer/StockConsumerTest.java              # 4 个单元测试
└── service/OrderServiceTest.java                # 2 个单元测试
```

---

## 前置条件

1. **RocketMQ Broker + NameServer** 已在本机启动，监听 `127.0.0.1:9876`
2. JDK 17+
3. Maven 3.6+

启动 RocketMQ（Linux/macOS）：
```bash
# NameServer
nohup sh bin/mqnamesrv &

# Broker（单机模式）
nohup sh bin/mqbroker -n localhost:9876 autoCreateTopicEnable=true &
```

启动 RocketMQ（Windows）：
```bat
start bin\mqnamesrv.cmd
start bin\mqbroker.cmd -n localhost:9876 autoCreateTopicEnable=true
```

---

## 启动服务

```bash
mvn spring-boot:run
```

服务端口：`8080`

H2 控制台（可查看实时表数据）：`http://localhost:8080/h2-console`
- JDBC URL：`jdbc:h2:mem:rocketmq_demo`
- 用户名：`sa`，密码：空

---

## 功能测试：验证分布式事务

### 方式一：curl（推荐）

**正常下单（prod_001 初始库存 100）**
```bash
curl -X POST "http://localhost:8080/order/place?productId=prod_001&count=2"
```

**预期控制台日志（按顺序出现）**：
```
[OrderService] 半消息已发送 orderNo=xxxx, sendStatus=SEND_OK
[Listener] >>> 开始执行本地事务...
[Listener] >>> 本地事务成功，orderNo=xxxx
[Consumer] >>> 收到库存扣减消息：StockDecrDTO(productId=prod_001, count=2, orderNo=xxxx)
[Consumer] >>> 库存扣减成功，orderNo=xxxx
```

---

**验证幂等性（重复发送相同 orderNo）**

> 幂等由 `stock_deduction_log` 去重表保证，重复消息不会二次扣库存。
> 直接测试方法：快速连续发两次相同请求（每次 orderNo 由 UUID 生成，
> 若需测试重复，可在 H2 控制台手动构造或修改代码固定 orderNo）。

---

**库存不足场景**
```bash
curl -X POST "http://localhost:8080/order/place?productId=prod_002&count=9999"
```

**预期日志**：
```
[Listener] >>> 本地事务成功，orderNo=xxxx       ← 订单写库成功
[Consumer] >>> 收到库存扣减消息：...
# RuntimeException 抛出，RocketMQ 触发重试（默认重试16次）
```

---

### 方式二：浏览器 / Postman

```
POST http://localhost:8080/order/place?productId=prod_001&count=5
```

---

## 单元测试

单元测试**无需 RocketMQ Broker 运行**，全程 Mockito 模拟，可独立执行。

```bash
# 执行全部单元测试
mvn test

# 只执行某个测试类
mvn test -Dtest=OrderTransactionListenerTest
mvn test -Dtest=StockConsumerTest
mvn test -Dtest=OrderServiceTest
```

### 各测试类覆盖场景

**OrderTransactionListenerTest**（4 个用例）

| 用例 | 验证点 |
|---|---|
| `executeLocalTransaction_success` | DB 写入成功 → 返回 `COMMIT` |
| `executeLocalTransaction_dbException` | DB 抛异常 → 返回 `ROLLBACK` |
| `checkLocalTransaction_orderExists` | 订单存在 → 返回 `COMMIT`（补偿提交） |
| `checkLocalTransaction_orderNotExists` | 订单不存在 → 返回 `ROLLBACK`（补偿回滚） |

**StockConsumerTest**（4 个用例）

| 用例 | 验证点 |
|---|---|
| `onMessage_firstConsume` | 首次消费 → 写去重日志 + 扣库存 |
| `onMessage_duplicateConsume` | 重复消费 → 幂等跳过，`decrStock` 不被调用 |
| `onMessage_stockInsufficient` | 库存不足（返回 0 行）→ 抛 `RuntimeException` 触发重试 |
| `onMessage_dbException` | DB 异常 → 向上抛出，触发 RocketMQ 重试 |

**OrderServiceTest**（2 个用例）

| 用例 | 验证点 |
|---|---|
| `placeOrder_shouldSendTransactionMessage` | Topic 正确、payload 字段正确、Order arg 与 DTO orderNo 一致 |
| `placeOrder_messageShouldContainOrderNoHeader` | Message Header 包含非空 `orderNo` |

---

## 数据库表结构

```sql
-- 初始库存
-- prod_001: 100 件
-- prod_002: 50 件

order_info          -- 订单表（order_no 唯一索引）
stock               -- 库存表（stock_count >= 0 由 WHERE 子句保证）
stock_deduction_log -- 幂等去重表（unique_key = orderNo，主键唯一约束）
```

---

## 关键设计说明

| 设计点 | 实现方式 |
|---|---|
| 分布式事务 | RocketMQ 事务消息（两阶段提交 + 回查补偿） |
| 防超卖 | `UPDATE stock SET stock_count = stock_count - ? WHERE product_id = ? AND stock_count >= ?` |
| 幂等性 | `stock_deduction_log` 表主键唯一约束，捕获 `DuplicateKeyException` 跳过重复 |
| 事务回查 | `checkLocalTransaction` 反查 `order_info` 表确认本地事务状态 |
