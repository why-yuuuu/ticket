package com.curtain.ticket.coupon;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponClaimMapper extends BaseMapper<CouponClaim> {

    @Update("""
            UPDATE coupon_claim
               SET status = 'LOCKED'
             WHERE id = #{claimId}
               AND user_id = #{userId}
               AND status = 'AVAILABLE'
            """)
    int lock(
            @Param("claimId") long claimId,
            @Param("userId") long userId);

    @Update("""
            UPDATE coupon_claim
               SET status = 'AVAILABLE', used_at = NULL
             WHERE id = #{claimId}
               AND user_id = #{userId}
               AND status = 'LOCKED'
            """)
    int unlock(
            @Param("claimId") long claimId,
            @Param("userId") long userId);

    @Update("""
            UPDATE coupon_claim
               SET status = 'USED', used_at = #{usedAt}
             WHERE id = #{claimId}
               AND user_id = #{userId}
               AND status = 'LOCKED'
            """)
    int markUsed(
            @Param("claimId") long claimId,
            @Param("userId") long userId,
            @Param("usedAt") java.time.LocalDateTime usedAt);

    @Update("""
            UPDATE coupon_claim
               SET status = 'AVAILABLE', used_at = NULL
             WHERE id = #{claimId}
               AND user_id = #{userId}
               AND status = 'USED'
            """)
    int restoreAfterRefund(
            @Param("claimId") long claimId,
            @Param("userId") long userId);
}
