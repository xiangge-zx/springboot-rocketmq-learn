package com.xuan.it.listener;

import com.xuan.it.entity.Order;
import com.xuan.it.mapper.OrderMapper;
import jakarta.annotation.Resource;
import org.apache.rocketmq.spring.annotation.RocketMQTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 事务监听器 —— 两阶段提交的核心
 *
 * 第一阶段 executeLocalTransaction：半消息发送成功后立即回调，执行本地写库。
 * 第二阶段 checkLocalTransaction  ：Broker 长时间未收到 Commit/Rollback 时回调，
 *                                  通过查库来补偿确认事务状态。
 */
@Component
@RocketMQTransactionListener(rocketMQTemplateBeanName = "rocketMQTemplate")
public class OrderTransactionListener implements RocketMQLocalTransactionListener {

    @Resource
    private OrderMapper orderMapper;

    // -------------------------------------------------------------------------
    // 阶段一：执行本地事务
    // -------------------------------------------------------------------------

    @Override
    public RocketMQLocalTransactionState executeLocalTransaction(Message msg, Object arg) {
        System.out.println("[Listener] >>> 开始执行本地事务...");

        Order order = (Order) arg;   // 从 sendMessageInTransaction 第三个参数取得

        try {
            orderMapper.insert(order);
            System.out.printf("[Listener] >>> 本地事务成功，orderNo=%s%n", order.getOrderNo());
            // 通知 Broker：消息可以投递给消费者了
            return RocketMQLocalTransactionState.COMMIT;

        } catch (Exception e) {
            System.out.printf("[Listener] >>> 本地事务失败：%s%n", e.getMessage());
            // 通知 Broker：丢弃半消息，消费者不可见
            return RocketMQLocalTransactionState.ROLLBACK;
        }
    }

    // -------------------------------------------------------------------------
    // 阶段二：事务状态回查（网络超时 / 服务宕机的兜底补偿）
    // -------------------------------------------------------------------------

    @Override
    public RocketMQLocalTransactionState checkLocalTransaction(Message msg) {
        System.out.println("[Listener] >>> Broker 发起事务回查...");

        // 从消息头取出订单号（生产者发送时放入）
        String orderNo = (String) msg.getHeaders().get("orderNo");

        // 反向查库：订单存在 → 本地事务已成功 → COMMIT；否则 → ROLLBACK
        Order order = orderMapper.selectByOrderNo(orderNo);

        if (Objects.nonNull(order)) {
            System.out.printf("[Listener] >>> 回查结果：订单 %s 存在，提交消息%n", orderNo);
            return RocketMQLocalTransactionState.COMMIT;
        } else {
            System.out.printf("[Listener] >>> 回查结果：订单 %s 不存在，回滚消息%n", orderNo);
            // 若不确定（如事务仍在执行），可返回 UNKNOWN 让 Broker 稍后再查
            return RocketMQLocalTransactionState.ROLLBACK;
        }
    }
}
