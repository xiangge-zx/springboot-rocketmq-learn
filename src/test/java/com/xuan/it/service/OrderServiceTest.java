package com.xuan.it.service;

import com.xuan.it.dto.StockDecrDTO;
import com.xuan.it.entity.Order;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * OrderService 单元测试
 *
 * 验证 placeOrder 方法是否正确构造并发送事务消息。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService 单元测试")
class OrderServiceTest {

    @InjectMocks
    private OrderService orderService;

    @Mock
    private RocketMQTemplate rocketMQTemplate;

    @Test
    @DisplayName("placeOrder 应调用 sendMessageInTransaction，消息体和 arg 字段应正确")
    @SuppressWarnings("unchecked")
    void placeOrder_shouldSendTransactionMessageWithCorrectPayload() {
        // 模拟 RocketMQTemplate 的返回值（事务结果对象）
        when(rocketMQTemplate.sendMessageInTransaction(anyString(), any(Message.class), any()))
                .thenReturn(mock(TransactionSendResult.class));

        orderService.placeOrder("prod_001", 3);

        // 捕获实际传入的参数，进行断言
        ArgumentCaptor<String> topicCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Message> msgCaptor = ArgumentCaptor.forClass(Message.class);
        ArgumentCaptor<Object> argCaptor = ArgumentCaptor.forClass(Object.class);

        verify(rocketMQTemplate, times(1))
                .sendMessageInTransaction(topicCaptor.capture(), msgCaptor.capture(), argCaptor.capture());

        // 验证 Topic
        assertThat(topicCaptor.getValue()).isEqualTo(OrderService.TX_TOPIC);

        // 验证消息体（StockDecrDTO）
        StockDecrDTO payload = (StockDecrDTO) msgCaptor.getValue().getPayload();
        assertThat(payload.getProductId()).isEqualTo("prod_001");
        assertThat(payload.getCount()).isEqualTo(3);
        assertThat(payload.getOrderNo()).isNotBlank();

        // 验证透传给监听器的 Order 对象
        Order order = (Order) argCaptor.getValue();
        assertThat(order.getProductId()).isEqualTo("prod_001");
        assertThat(order.getCount()).isEqualTo(3);
        assertThat(order.getOrderNo()).isNotBlank();
        assertThat(order.getStatus()).isEqualTo(0);   // 初始状态为"创建中"

        // 消息体中的 orderNo 与 Order 中的 orderNo 应该一致
        assertThat(payload.getOrderNo()).isEqualTo(order.getOrderNo());
    }

    @Test
    @DisplayName("消息 Header 中应包含 orderNo 字段")
    @SuppressWarnings("unchecked")
    void placeOrder_messageShouldContainOrderNoHeader() {
        when(rocketMQTemplate.sendMessageInTransaction(anyString(), any(Message.class), any()))
                .thenReturn(mock(TransactionSendResult.class));

        orderService.placeOrder("prod_002", 1);

        ArgumentCaptor<Message> msgCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rocketMQTemplate).sendMessageInTransaction(anyString(), msgCaptor.capture(), any());

        String orderNoInHeader = (String) msgCaptor.getValue().getHeaders().get("orderNo");
        assertThat(orderNoInHeader).isNotBlank();
    }
}
