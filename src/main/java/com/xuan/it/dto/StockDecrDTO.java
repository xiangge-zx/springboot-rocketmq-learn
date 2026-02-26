package com.xuan.it.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 库存扣减消息 DTO
 * 作为 RocketMQ 消息体在生产者与消费者之间传递
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class StockDecrDTO {

    private String productId;

    private Integer count;

    /**
     * 订单号，随消息体透传，消费者用它作为幂等唯一键
     */
    private String orderNo;
}
