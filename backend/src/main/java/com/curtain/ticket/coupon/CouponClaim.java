package com.curtain.ticket.coupon;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coupon_claim")
public class CouponClaim {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long couponTemplateId;
    private Long userId;
    private String status;
    private LocalDateTime claimedAt;
    private LocalDateTime usedAt;
    private LocalDateTime updatedAt;

    public Long id() { return id; }
    public Long couponTemplateId() { return couponTemplateId; }
    public Long userId() { return userId; }
    public String status() { return status; }
    public LocalDateTime claimedAt() { return claimedAt; }
    public LocalDateTime usedAt() { return usedAt; }
}
