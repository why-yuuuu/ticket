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
@TableName("seat_hold")
public class SeatHold {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String holdToken;
    private Long userId;
    private Long screeningId;
    private Long screeningSeatId;
    private LocalDateTime expiresAt;
    private Boolean consumed;

    public Long id() { return id; }
    public String holdToken() { return holdToken; }
    public Long userId() { return userId; }
    public Long screeningId() { return screeningId; }
    public Long screeningSeatId() { return screeningSeatId; }
    public LocalDateTime expiresAt() { return expiresAt; }
    public Boolean consumed() { return consumed; }
}

