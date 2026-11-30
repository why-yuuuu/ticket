package com.curtain.ticket.ticketing;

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
@TableName("ticket")
public class Ticket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderItemId;
    private Long screeningId;
    private Long userId;
    private String ticketNo;
    private String pickupCode;
    private String status;
    private LocalDateTime issuedAt;
    private LocalDateTime usedAt;

    public Long id() { return id; }
    public Long orderItemId() { return orderItemId; }
    public Long screeningId() { return screeningId; }
    public Long userId() { return userId; }
    public String ticketNo() { return ticketNo; }
    public String pickupCode() { return pickupCode; }
    public String status() { return status; }
    public LocalDateTime issuedAt() { return issuedAt; }
    public LocalDateTime usedAt() { return usedAt; }
}

