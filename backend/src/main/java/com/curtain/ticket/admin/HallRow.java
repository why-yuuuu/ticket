package com.curtain.ticket.admin;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class HallRow {
    private Long id;
    private Long cinemaId;
    private String name;
    private Integer seatRows;
    private Integer seatColumns;
    private String screenType;

    public Long id() { return id; }
    public Long cinemaId() { return cinemaId; }
    public String name() { return name; }
    public Integer seatRows() { return seatRows; }
    public Integer seatColumns() { return seatColumns; }
    public String screenType() { return screenType; }
}
