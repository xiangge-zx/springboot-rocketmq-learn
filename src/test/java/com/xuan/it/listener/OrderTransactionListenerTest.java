package com.xuan.it.listener;

import com.xuan.it.entity.Order;
import com.xuan.it.mapper.OrderMapper;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHeaders;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * OrderTransactionListener 单元测试
 *
 * 无需 RocketMQ Broker，全程使用 Mockito 模拟依赖。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderTransactionListener 单元测试")
class OrderTransactionListenerTest {

    @InjectMocks
    private OrderTransactionListener listener;

    @Mock
    private OrderMapper orderMapper;

    // =========================================================================
    // executeLocalTransaction 测试
    // =========================================================================

    @Test
    @DisplayName("本地事务执行成功 → 应返回 COMMIT")
    void executeLocalTransaction_success_shouldReturnCommit() {
        Order order = new Order(null, "order-001", "prod_001", 2, new BigDecimal("99.90"), 0);
        Message<?> msg = mock(Message.class);

        when(orderMapper.insert(order)).thenReturn(1);

        RocketMQLocalTransactionState state = listener.executeLocalTransaction(msg, order);

        assertThat(state).isEqualTo(RocketMQLocalTransactionState.COMMIT);
        verify(orderMapper, times(1)).insert(order);
    }

    @Test
    @DisplayName("本地事务抛出异常 → 应返回 ROLLBACK")
    void executeLocalTransaction_dbException_shouldReturnRollback() {
        Order order = new Order(null, "order-002", "prod_001", 2, new BigDecimal("99.90"), 0);
        Message<?> msg = mock(Message.class);

        when(orderMapper.insert(order)).thenThrow(new RuntimeException("DB 连接失败"));

        RocketMQLocalTransactionState state = listener.executeLocalTransaction(msg, order);

        assertThat(state).isEqualTo(RocketMQLocalTransactionState.ROLLBACK);
    }

    // =========================================================================
    // checkLocalTransaction 测试
    // =========================================================================

    @Test
    @DisplayName("回查时订单存在 → 应返回 COMMIT（补偿提交）")
    void checkLocalTransaction_orderExists_shouldReturnCommit() {
        Order existingOrder = new Order(1L, "order-001", "prod_001", 2, new BigDecimal("99.90"), 0);

        Map<String, Object> headers = new HashMap<>();
        headers.put("orderNo", "order-001");
        Message<?> msg = mockMessageWithHeaders(headers);

        when(orderMapper.selectByOrderNo("order-001")).thenReturn(existingOrder);

        RocketMQLocalTransactionState state = listener.checkLocalTransaction(msg);

        assertThat(state).isEqualTo(RocketMQLocalTransactionState.COMMIT);
    }

    @Test
    @DisplayName("回查时订单不存在 → 应返回 ROLLBACK（补偿回滚）")
    void checkLocalTransaction_orderNotExists_shouldReturnRollback() {
        Map<String, Object> headers = new HashMap<>();
        headers.put("orderNo", "order-999");
        Message<?> msg = mockMessageWithHeaders(headers);

        when(orderMapper.selectByOrderNo("order-999")).thenReturn(null);

        RocketMQLocalTransactionState state = listener.checkLocalTransaction(msg);

        assertThat(state).isEqualTo(RocketMQLocalTransactionState.ROLLBACK);
    }

    // =========================================================================
    // 工具方法
    // =========================================================================

    private Message<?> mockMessageWithHeaders(Map<String, Object> headerMap) {
        Message<?> msg = mock(Message.class);
        when(msg.getHeaders()).thenReturn(new MessageHeaders(headerMap));
        return msg;
    }
}
