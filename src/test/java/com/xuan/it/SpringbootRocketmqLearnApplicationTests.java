package com.xuan.it;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 集成测试入口
 *
 * ⚠️  运行此测试前需启动 RocketMQ Server（默认 127.0.0.1:9876）。
 *    没有 Broker 时 @RocketMQMessageListener 消费者无法建立连接，测试会失败。
 *
 *    若只想跑单元测试（不依赖 Broker），请直接运行：
 *      - OrderTransactionListenerTest
 *      - StockConsumerTest
 *      - OrderServiceTest
 */
@Disabled("集成测试：需要启动 RocketMQ Server (127.0.0.1:9876) 后再运行")
@SpringBootTest
class SpringbootRocketmqLearnApplicationTests {

    @Test
    void contextLoads() {
        // 验证 Spring 上下文能否在连接 RocketMQ Broker 的情况下正常加载
    }
}
