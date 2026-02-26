package com.xuan.it.controller;

import com.xuan.it.service.OrderService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 订单控制器
 *
 * 测试接口：POST /order/place?productId=prod_001&count=2
 */
@RestController
@RequestMapping("/order")
public class OrderController {

    @Resource
    private OrderService orderService;

    @PostMapping("/place")
    public String placeOrder(
            @RequestParam String productId,
            @RequestParam Integer count) {

        orderService.placeOrder(productId, count);
        return "下单请求已提交，等待事务消息处理完成";
    }
}
