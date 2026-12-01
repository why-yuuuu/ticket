package com.curtain.ticket.admin;

import com.curtain.ticket.catalog.Cinema;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CinemaAdminMapper {

    @Select("""
            SELECT c.id, c.city_code, c.name, c.address, c.longitude, c.latitude,
                   c.phone, c.status
              FROM cinema c
             WHERE c.status = 'ACTIVE'
             ORDER BY c.city_code, c.id
            """)
    List<Cinema> findActiveCinemas();

    @Select("""
            SELECT COUNT(*)
              FROM cinema_admin
             WHERE cinema_id = #{cinemaId}
            """)
    Integer countForCinema(@Param("cinemaId") long cinemaId);

    @Insert("""
            INSERT INTO cinema_admin (user_id, cinema_id)
            VALUES (#{userId}, #{cinemaId})
            """)
    int bindCinema(
            @Param("userId") long userId,
            @Param("cinemaId") long cinemaId);

    @Select("""
            SELECT COUNT(*)
              FROM cinema_admin
             WHERE user_id = #{userId}
            """)
    Integer countForUser(@Param("userId") long userId);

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

    @Insert("""
            INSERT INTO hall (cinema_id, name, seat_rows, seat_columns, screen_type)
            VALUES (#{cinemaId}, #{name}, #{seatRows}, #{seatColumns}, #{screenType})
            """)
    int insertHall(
            @Param("cinemaId") long cinemaId,
            @Param("name") String name,
            @Param("seatRows") int seatRows,
            @Param("seatColumns") int seatColumns,
            @Param("screenType") String screenType);

    @Insert("""
            INSERT INTO hall_seat (hall_id, row_no, column_no, seat_label, seat_type, enabled)
            SELECT #{hallId}, rows_generated.n, columns_generated.n,
                   CONCAT(CHAR(64 + rows_generated.n), columns_generated.n),
                   CASE WHEN rows_generated.n <= 2 THEN 'PREMIUM' ELSE 'NORMAL' END,
                   TRUE
              FROM (
                    WITH RECURSIVE row_numbers AS (
                        SELECT 1 AS n
                        UNION ALL
                        SELECT n + 1 FROM row_numbers WHERE n < #{seatRows}
                    )
                    SELECT n FROM row_numbers
              ) rows_generated
              CROSS JOIN (
                    WITH RECURSIVE column_numbers AS (
                        SELECT 1 AS n
                        UNION ALL
                        SELECT n + 1 FROM column_numbers WHERE n < #{seatColumns}
                    )
                    SELECT n FROM column_numbers
              ) columns_generated
            """)
    int insertHallSeats(
            @Param("hallId") long hallId,
            @Param("seatRows") int seatRows,
            @Param("seatColumns") int seatColumns);

    @Update("""
            UPDATE hall
               SET name = #{name}, seat_rows = #{seatRows},
                   seat_columns = #{seatColumns}, screen_type = #{screenType}
             WHERE id = #{hallId}
            """)
    int updateHall(
            @Param("hallId") long hallId,
            @Param("name") String name,
            @Param("seatRows") int seatRows,
            @Param("seatColumns") int seatColumns,
            @Param("screenType") String screenType);

    @Delete("DELETE FROM hall_seat WHERE hall_id = #{hallId}")
    int deleteHallSeats(@Param("hallId") long hallId);

    @Select("SELECT COUNT(*) FROM hall_seat WHERE hall_id = #{hallId} AND enabled = TRUE")
    long countHallSeats(@Param("hallId") long hallId);

    @Select("""
            SELECT COUNT(*)
              FROM screening_seat ss
              JOIN screening s ON s.id = ss.screening_id
             WHERE s.hall_id = #{hallId}
            """)
    long countHallSnapshots(@Param("hallId") long hallId);
}

