package com.curtain.ticket.admin;

import com.curtain.ticket.catalog.Cinema;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface CinemaAdminMapper {

    @Select("""
            SELECT COUNT(*)
              FROM cinema_admin
             WHERE user_id = #{userId}
               AND cinema_id = #{cinemaId}
            """)
    Integer countForUserAndCinema(
            @Param("userId") long userId,
            @Param("cinemaId") long cinemaId);

    @Select("""
            SELECT c.id, c.city_code, c.name, c.address, c.longitude, c.latitude,
                   c.phone, c.status
              FROM cinema c
              JOIN cinema_admin ca ON ca.cinema_id = c.id
             WHERE ca.user_id = #{userId}
               AND c.status = 'ACTIVE'
             ORDER BY c.id
            """)
    List<Cinema> findCinemasForUser(@Param("userId") long userId);

    @Select("""
            SELECT id, cinema_id, name, seat_rows, seat_columns, screen_type
              FROM hall
             WHERE cinema_id = #{cinemaId}
             ORDER BY id
            """)
    List<HallRow> findHalls(@Param("cinemaId") long cinemaId);

    @Select("""
            SELECT t.ticket_no AS ticket_no,
                   m.title AS movie_title,
                   oi.seat_label AS seat_label,
                   u.nickname AS operator_name,
                   c.checked_at AS checked_at
              FROM checkin c
              JOIN ticket t ON t.id = c.ticket_id
              JOIN order_item oi ON oi.id = t.order_item_id
              JOIN screening s ON s.id = t.screening_id
              JOIN movie m ON m.id = s.movie_id
              JOIN app_user u ON u.id = c.operator_id
             WHERE c.cinema_id = #{cinemaId}
             ORDER BY c.checked_at DESC
             LIMIT 100
            """)
    List<AdminCheckinRow> findCheckins(@Param("cinemaId") long cinemaId);
}

