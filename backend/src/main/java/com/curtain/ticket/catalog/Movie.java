package com.curtain.ticket.catalog;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("movie")
public class Movie {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String title;
    private String originalTitle;
    private String genre;
    private String director;
    private String castMembers;
    private String posterUrl;
    private String backdropUrl;
    private String synopsis;
    private Integer durationMinutes;
    private LocalDate releaseDate;
    private BigDecimal rating;
    private String status;

    public Long id() { return id; }
    public String title() { return title; }
    public String originalTitle() { return originalTitle; }
    public String genre() { return genre; }
    public String director() { return director; }
    public String castMembers() { return castMembers; }
    public String posterUrl() { return posterUrl; }
    public String backdropUrl() { return backdropUrl; }
    public String synopsis() { return synopsis; }
    public Integer durationMinutes() { return durationMinutes; }
    public LocalDate releaseDate() { return releaseDate; }
    public BigDecimal rating() { return rating; }
    public String status() { return status; }

    public List<String> genres() {
        if (genre == null || genre.isBlank()) {
            return List.of();
        }
        return Arrays.stream(genre.split("[,，/]"))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .toList();
    }
}

