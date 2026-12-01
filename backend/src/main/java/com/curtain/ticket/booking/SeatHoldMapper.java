package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SeatHoldMapper extends BaseMapper<SeatHold> {

    @Update("""
            UPDATE seat_hold
               SET consumed = TRUE
             WHERE hold_token = #{token}
               AND user_id = #{userId}
               AND consumed = FALSE
            """)
    int consume(
            @Param("token") String token,
            @Param("userId") long userId);
}

