package com.curtain.ticket.booking;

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
@TableName("ticket_order")
public class TicketOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long screeningId;
    private Integer originalAmount;
    private Integer discountAmount;
    private Long couponClaimId;
    private String status;
    private Integer totalAmount;
    private String contactName;
    private String contactPhone;
    private String idempotencyKey;
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;
    private LocalDateTime closedAt;
    private LocalDateTime refundedAt;
    private LocalDateTime createdAt;

    public Long id() { return id; }
    public String orderNo() { return orderNo; }
    public Long userId() { return userId; }
    public Long screeningId() { return screeningId; }
    public Integer originalAmount() { return originalAmount; }
    public Integer discountAmount() { return discountAmount; }
    public Long couponClaimId() { return couponClaimId; }
    public String status() { return status; }
    public Integer totalAmount() { return totalAmount; }
    public String contactName() { return contactName; }
    public String contactPhone() { return contactPhone; }
    public String idempotencyKey() { return idempotencyKey; }
    public LocalDateTime expiresAt() { return expiresAt; }
    public LocalDateTime paidAt() { return paidAt; }
    public LocalDateTime closedAt() { return closedAt; }
    public LocalDateTime refundedAt() { return refundedAt; }
    public LocalDateTime createdAt() { return createdAt; }
}

