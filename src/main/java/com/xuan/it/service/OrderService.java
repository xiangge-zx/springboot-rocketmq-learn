package com.xuan.it.service;

import com.xuan.it.dto.StockDecrDTO;
import com.xuan.it.entity.Order;
import jakarta.annotation.Resource;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * 订单服务 —— 事务消息生产者
 *
 * 核心流程：
 * 1. 构造"库存扣减"消息体
 * 2. 调用 sendMessageInTransaction 发送半消息
 * 3. RocketMQ 回调 OrderTransactionListener#executeLocalTransaction 执行本地写库
 * 4. 本地事务结果决定消息是 COMMIT（投递给消费者）还是 ROLLBACK（丢弃）
 *
 * 注意：这里故意不加 @Transactional，本地事务由监听器负责。
 */
@Service
public class OrderService {

    @Resource
    private RocketMQTemplate rocketMQTemplate;

    /** Topic 需与消费者监听的 Topic 保持一致 */
    public static final String TX_TOPIC = "stock-tx-topic";

    public void placeOrder(String productId, Integer count) {
        // 1. 构造订单对象（此时尚未入库）
        String orderNo = UUID.randomUUID().toString().replace("-", "");
        Order order = new Order(null, orderNo, productId, count, new BigDecimal("99.90"), 0);

        // 2. 构造消息体：告知库存服务扣减哪个商品、扣多少
        StockDecrDTO stockDTO = new StockDecrDTO(productId, count, orderNo);

        Message<StockDecrDTO> msg = MessageBuilder
                .withPayload(stockDTO)
                // Header 中额外存一份 orderNo，供事务回查时使用
                .setHeader("orderNo", orderNo)
                .build();

        // 3. 发送事务消息
        //    第三个参数 order 会被透传到 executeLocalTransaction(msg, arg) 的 arg
        TransactionSendResult result = rocketMQTemplate.sendMessageInTransaction(
                TX_TOPIC, msg, order
        );

        System.out.printf("[OrderService] 半消息已发送 orderNo=%s, sendStatus=%s%n",
                orderNo, result.getSendStatus());
    }
}
