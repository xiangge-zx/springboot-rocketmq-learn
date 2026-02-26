package com.xuan.it.consumer;

import com.xuan.it.dto.StockDecrDTO;
import com.xuan.it.mapper.StockLogMapper;
import com.xuan.it.mapper.StockMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * StockConsumer 单元测试
 *
 * 测试三个核心场景：
 *   1. 正常首次消费 → 扣库存
 *   2. 重复消费（幂等）→ 跳过扣库存
 *   3. 库存不足 → 抛出异常触发重试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StockConsumer 单元测试")
class StockConsumerTest {

    @InjectMocks
    private StockConsumer consumer;

    @Mock
    private StockMapper stockMapper;

    @Mock
    private StockLogMapper stockLogMapper;

    @Test
    @DisplayName("首次消费 → 写去重日志 + 扣减库存")
    void onMessage_firstConsume_shouldDecrStock() {
        StockDecrDTO dto = new StockDecrDTO("prod_001", 2, "order-001");

        when(stockLogMapper.insertLog("order-001")).thenReturn(1);
        when(stockMapper.decrStock("prod_001", 2)).thenReturn(1);

        consumer.onMessage(dto);

        verify(stockLogMapper, times(1)).insertLog("order-001");
        verify(stockMapper, times(1)).decrStock("prod_001", 2);
    }

    @Test
    @DisplayName("重复消费（DuplicateKeyException）→ 幂等跳过，不扣库存")
    void onMessage_duplicateConsume_shouldSkipAndNotThrow() {
        StockDecrDTO dto = new StockDecrDTO("prod_001", 2, "order-001");

        // 去重表已有记录，触发主键冲突
        when(stockLogMapper.insertLog("order-001"))
                .thenThrow(new DuplicateKeyException("Duplicate entry"));

        // 不应抛出异常（视为消费成功）
        consumer.onMessage(dto);

        // 库存不应被扣减
        verify(stockMapper, never()).decrStock(any(), any());
    }

    @Test
    @DisplayName("库存不足（decrStock 返回 0）→ 抛出 RuntimeException 触发重试")
    void onMessage_stockInsufficient_shouldThrowRuntimeException() {
        StockDecrDTO dto = new StockDecrDTO("prod_001", 9999, "order-002");

        when(stockLogMapper.insertLog("order-002")).thenReturn(1);
        when(stockMapper.decrStock("prod_001", 9999)).thenReturn(0);

        assertThrows(RuntimeException.class, () -> consumer.onMessage(dto));
    }

    @Test
    @DisplayName("库存扣减 DB 异常 → 向上抛出，让 RocketMQ 重试")
    void onMessage_dbException_shouldRethrow() {
        StockDecrDTO dto = new StockDecrDTO("prod_001", 1, "order-003");

        when(stockLogMapper.insertLog("order-003")).thenReturn(1);
        when(stockMapper.decrStock("prod_001", 1))
                .thenThrow(new RuntimeException("DB 超时"));

        assertThrows(RuntimeException.class, () -> consumer.onMessage(dto));
    }
}
