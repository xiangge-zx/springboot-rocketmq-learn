package com.xuan.it.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 订单实体
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Order {

    private Long id;

    /** 订单号（全局唯一，用于事务回查和幂等判断） */
    private String orderNo;

    private String productId;

    private Integer count;

    private BigDecimal amount;

    /** 0-创建中  1-已支付  2-已取消 */
    private Integer status;
}
