package com.curtain.ticket.ticketing;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface TicketMapper extends BaseMapper<Ticket> {

    @Update("""
            UPDATE ticket
               SET status = 'USED', used_at = #{usedAt}
             WHERE id = #{ticketId}
               AND status = 'ISSUED'
            """)
    int markUsed(@Param("ticketId") long ticketId, @Param("usedAt") java.time.LocalDateTime usedAt);
}

