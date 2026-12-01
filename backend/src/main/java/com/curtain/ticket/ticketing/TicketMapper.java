package com.curtain.ticket.ticketing;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.util.List;

@Mapper
public interface TicketMapper extends BaseMapper<Ticket> {

    @Update("""
            UPDATE ticket
               SET status = 'USED', used_at = #{usedAt}
             WHERE id = #{ticketId}
               AND status = 'ISSUED'
            """)
    int markUsed(@Param("ticketId") long ticketId, @Param("usedAt") java.time.LocalDateTime usedAt);

    @Select("""
            SELECT t.id, t.order_item_id, t.screening_id, t.user_id, t.ticket_no,
                   t.pickup_code, t.status, t.issued_at, t.used_at
              FROM ticket t
              JOIN order_item oi ON oi.id = t.order_item_id
              JOIN ticket_order o ON o.id = oi.order_id
             WHERE o.order_no = #{orderNo}
               AND t.status = 'ISSUED'
             ORDER BY t.id
            """)
    List<Ticket> findIssuedByOrderNo(@Param("orderNo") String orderNo);

    @Select("""
            SELECT t.id, t.order_item_id, t.screening_id, t.user_id, t.ticket_no,
                   t.pickup_code, t.status, t.issued_at, t.used_at
              FROM ticket t
              JOIN order_item oi ON oi.id = t.order_item_id
              JOIN ticket_order o ON o.id = oi.order_id
             WHERE o.order_no = #{orderNo}
             ORDER BY t.id
            """)
    List<Ticket> findAnyByOrderNo(@Param("orderNo") String orderNo);

    @Update("""
            UPDATE ticket t
              JOIN order_item oi ON oi.id = t.order_item_id
              JOIN ticket_order o ON o.id = oi.order_id
               SET t.status = 'VOID'
             WHERE o.order_no = #{orderNo}
               AND t.status = 'ISSUED'
            """)
    int voidIssuedByOrderNo(@Param("orderNo") String orderNo);

    @Select("""
            SELECT COUNT(*)
              FROM ticket t
              JOIN order_item oi ON oi.id = t.order_item_id
             WHERE oi.order_id = #{orderId}
               AND t.status <> 'USED'
            """)
    long countUnusedForOrder(@Param("orderId") long orderId);

    @Select("""
            SELECT DISTINCT oi.order_id
              FROM ticket t
              JOIN order_item oi ON oi.id = t.order_item_id
             WHERE t.id = #{ticketId}
            """)
    Long findOrderIdForTicket(@Param("ticketId") long ticketId);
}

