package com.curtain.ticket.scheduling;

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
@TableName("screening_seat")
public class ScreeningSeat {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long screeningId;
    private Long hallSeatId;
    private Integer rowNo;
    private Integer columnNo;
    private String seatLabel;
    private Integer price;
    private String status;
    private String holdToken;
    private LocalDateTime holdExpiresAt;
    private Integer version;

    public Long id() { return id; }
    public Long screeningId() { return screeningId; }
    public Long hallSeatId() { return hallSeatId; }
    public Integer rowNo() { return rowNo; }
    public Integer columnNo() { return columnNo; }
    public String seatLabel() { return seatLabel; }
    public Integer price() { return price; }
    public String status() { return status; }
    public String holdToken() { return holdToken; }
    public LocalDateTime holdExpiresAt() { return holdExpiresAt; }
    public Integer version() { return version; }
}

