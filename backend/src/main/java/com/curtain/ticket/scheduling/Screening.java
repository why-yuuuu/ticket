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
@TableName("screening")
public class Screening {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long movieId;
    private Long cinemaId;
    private Long hallId;
    private LocalDateTime startsAt;
    private LocalDateTime endsAt;
    private String language;
    private String format;
    private Integer basePrice;
    private String status;

    public Long id() { return id; }
    public Long movieId() { return movieId; }
    public Long cinemaId() { return cinemaId; }
    public Long hallId() { return hallId; }
    public LocalDateTime startsAt() { return startsAt; }
    public LocalDateTime endsAt() { return endsAt; }
    public String language() { return language; }
    public String format() { return format; }
    public Integer basePrice() { return basePrice; }
    public String status() { return status; }
}

