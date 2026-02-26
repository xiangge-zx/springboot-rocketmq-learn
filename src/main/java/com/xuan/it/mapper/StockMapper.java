package com.xuan.it.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StockMapper {

    /**
     * 原子扣减库存（WHERE stock_count >= count 防超卖）
     *
     * @return 受影响行数；0 表示库存不足
     */
    @Update("UPDATE stock SET stock_count = stock_count - #{count} " +
            "WHERE product_id = #{productId} AND stock_count >= #{count}")
    int decrStock(@Param("productId") String productId, @Param("count") Integer count);
}
