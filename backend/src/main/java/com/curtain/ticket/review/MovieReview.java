package com.curtain.ticket.review;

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
@TableName("movie_review")
public class MovieReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long userId;
    private Long movieId;
    private Long cinemaId;
    private Integer rating;
    private String content;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long id() { return id; }
    public Long ticketId() { return ticketId; }
    public Long userId() { return userId; }
    public Long movieId() { return movieId; }
    public Long cinemaId() { return cinemaId; }
    public Integer rating() { return rating; }
    public String content() { return content; }
    public String status() { return status; }
    public LocalDateTime createdAt() { return createdAt; }
}
