package com.xuan.it.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StockLogMapper {

    /**
     * 插入去重日志
     * unique_key 是主键，重复插入会抛出 DuplicateKeyException，
     * 消费者借此实现幂等消费。
     */
    @Insert("INSERT INTO stock_deduction_log(unique_key) VALUES(#{uniqueKey})")
    int insertLog(String uniqueKey);
}
