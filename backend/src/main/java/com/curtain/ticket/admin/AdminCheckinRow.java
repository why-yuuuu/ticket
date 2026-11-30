package com.curtain.ticket.admin;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminCheckinRow {
    private String ticketNo;
    private String movieTitle;
    private String seatLabel;
    private String operatorName;
    private String checkedAt;
}
