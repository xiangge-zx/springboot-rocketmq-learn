package com.xuan.it.consumer;

import com.xuan.it.dto.StockDecrDTO;
import com.xuan.it.mapper.StockLogMapper;
import com.xuan.it.mapper.StockMapper;
import jakarta.annotation.Resource;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 库存消费者 —— 最终一致性落地 + 幂等性保证
 *
 * RocketMQ 保证"至少投递一次"，网络抖动时可能重复投递。
 * 通过"去重表 + 数据库唯一索引"实现幂等，防止库存被重复扣减。
 */
@Component
@RocketMQMessageListener(
        topic = "stock-tx-topic",
        consumerGroup = "stock-consumer-group"
)
public class StockConsumer implements RocketMQListener<StockDecrDTO> {

    @Resource
    private StockMapper stockMapper;

    @Resource
    private StockLogMapper stockLogMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void onMessage(StockDecrDTO message) {
        System.out.printf("[Consumer] >>> 收到库存扣减消息：%s%n", message);

        String uniqueKey = message.getOrderNo();   // 以订单号作为幂等唯一键

        try {
            // 1. 插入去重日志（主键唯一索引保护）
            //    若已存在，抛出 DuplicateKeyException → 说明是重复消费，直接跳过
            stockLogMapper.insertLog(uniqueKey);

            // 2. 扣减库存（WHERE stock_count >= count 防超卖）
            int rows = stockMapper.decrStock(message.getProductId(), message.getCount());
            if (rows <= 0) {
                // 库存不足：抛出异常让事务回滚，同时触发 RocketMQ 重试
                throw new RuntimeException(
                        String.format("库存不足，productId=%s count=%d",
                                message.getProductId(), message.getCount()));
            }

            System.out.printf("[Consumer] >>> 库存扣减成功，orderNo=%s%n", uniqueKey);

        } catch (DuplicateKeyException e) {
            // 幂等处理：重复消息直接忽略，不抛出异常（告知 Broker 消费成功）
            System.out.printf("[Consumer] >>> 检测到重复消费，忽略消息 orderNo=%s%n", uniqueKey);
        }
        // 其他异常向上抛出，RocketMQ 将按重试策略再次投递
    }
}
