package com.xuan.it.mapper;

import com.xuan.it.entity.Order;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrderMapper {

    @Insert("INSERT INTO order_info(order_no, product_id, count, amount, status) " +
            "VALUES(#{orderNo}, #{productId}, #{count}, #{amount}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Order order);

    @Select("SELECT id, order_no, product_id, count, amount, status " +
            "FROM order_info WHERE order_no = #{orderNo}")
    Order selectByOrderNo(String orderNo);
}
