package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.util.List;

@Mapper
public interface TicketOrderMapper extends BaseMapper<TicketOrder> {

    @Update("""
            UPDATE ticket_order
               SET status = 'PAID', paid_at = #{paidAt}
             WHERE id = #{orderId}
               AND status = 'PENDING_PAYMENT'
            """)
    int markPaid(@Param("orderId") long orderId, @Param("paidAt") java.time.LocalDateTime paidAt);

    @Update("""
            UPDATE ticket_order
               SET status = 'TICKET_ISSUED'
             WHERE id = #{orderId}
               AND status = 'PAID'
            """)
    int markTicketIssued(@Param("orderId") long orderId);

    @Update("""
            UPDATE ticket_order
               SET status = 'USED'
             WHERE id = #{orderId}
               AND status = 'TICKET_ISSUED'
            """)
    int markUsed(@Param("orderId") long orderId);

    @Update("""
            UPDATE ticket_order
               SET status = 'REFUNDED', refunded_at = #{refundedAt}
             WHERE id = #{orderId}
               AND status = 'TICKET_ISSUED'
            """)
    int markRefunded(
            @Param("orderId") long orderId,
            @Param("refundedAt") java.time.LocalDateTime refundedAt);

    @Update("""
            UPDATE ticket_order
               SET coupon_claim_id = #{couponClaimId},
                   discount_amount = #{discountAmount},
                   total_amount = #{totalAmount}
             WHERE id = #{orderId}
               AND user_id = #{userId}
               AND status = 'PENDING_PAYMENT'
            """)
    int updateCoupon(
            @Param("orderId") long orderId,
            @Param("userId") long userId,
            @Param("couponClaimId") Long couponClaimId,
            @Param("discountAmount") int discountAmount,
            @Param("totalAmount") int totalAmount);

    @Update("""
            UPDATE ticket_order
               SET status = 'CLOSED', closed_at = #{closedAt}
             WHERE id = #{orderId}
               AND status = 'PENDING_PAYMENT'
            """)
    int close(@Param("orderId") long orderId, @Param("closedAt") java.time.LocalDateTime closedAt);

    @Select("""
            SELECT id, order_no, user_id, screening_id, original_amount, discount_amount,
                   coupon_claim_id, status, total_amount,
                   contact_name, contact_phone, idempotency_key, expires_at, paid_at, closed_at,
                   refunded_at,
                   created_at
              FROM ticket_order
             WHERE status = 'PENDING_PAYMENT'
               AND expires_at < #{now}
             ORDER BY expires_at
             LIMIT 100
            """)
    List<TicketOrder> findExpired(@Param("now") java.time.LocalDateTime now);
}

