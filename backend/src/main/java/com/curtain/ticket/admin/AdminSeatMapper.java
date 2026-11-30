package com.curtain.ticket.admin;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AdminSeatMapper {

    @Insert("""
            INSERT INTO screening_seat (
                screening_id, hall_seat_id, row_no, column_no, seat_label, price, status
            )
            SELECT #{screeningId}, hs.id, hs.row_no, hs.column_no, hs.seat_label,
                   #{basePrice} + IF(hs.row_no <= 2, 600, 0), 'AVAILABLE'
              FROM hall_seat hs
             WHERE hs.hall_id = #{hallId}
               AND hs.enabled = TRUE
            """)
    int createSnapshot(
            @Param("screeningId") long screeningId,
            @Param("hallId") long hallId,
            @Param("basePrice") int basePrice);

    @Update("""
            UPDATE screening_seat
               SET price = #{basePrice} + IF(row_no <= 2, 600, 0)
             WHERE screening_id = #{screeningId}
               AND status = 'AVAILABLE'
            """)
    int repriceAvailableSeats(
            @Param("screeningId") long screeningId,
            @Param("basePrice") int basePrice);
}
