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
@TableName("coupon_template")
public class CouponTemplate {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long cinemaId;
    private String name;
    private Integer discountAmount;
    private Integer minSpend;
    private Integer totalStock;
    private Integer remainingStock;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long id() { return id; }
    public Long cinemaId() { return cinemaId; }
    public String name() { return name; }
    public Integer discountAmount() { return discountAmount; }
    public Integer minSpend() { return minSpend; }
    public Integer totalStock() { return totalStock; }
    public Integer remainingStock() { return remainingStock; }
    public LocalDateTime startsAt() { return startsAt; }
    public LocalDateTime endsAt() { return endsAt; }
    public String status() { return status; }
}
