package com.curtain.ticket.booking;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("order_item")
public class OrderItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long screeningSeatId;
    private String seatLabel;
    private Integer unitPrice;

    public Long id() { return id; }
    public Long orderId() { return orderId; }
    public Long screeningSeatId() { return screeningSeatId; }
    public String seatLabel() { return seatLabel; }
    public Integer unitPrice() { return unitPrice; }
}

