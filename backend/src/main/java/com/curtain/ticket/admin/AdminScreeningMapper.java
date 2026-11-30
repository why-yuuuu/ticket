package com.curtain.ticket.admin;

import com.curtain.ticket.scheduling.Screening;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AdminScreeningMapper {

    @Select("""
            SELECT s.id, s.movie_id, s.cinema_id, s.hall_id, s.starts_at, s.ends_at,
                   s.language, s.format, s.base_price, s.status
              FROM screening s
             WHERE s.cinema_id = #{cinemaId}
               AND s.starts_at >= #{from}
               AND s.starts_at < #{to}
             ORDER BY s.starts_at, s.id
            """)
    List<Screening> findByCinemaAndWindow(
            @Param("cinemaId") long cinemaId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    @Select("""
            SELECT COUNT(*)
              FROM screening
             WHERE hall_id = #{hallId}
               AND status <> 'CLOSED'
               AND starts_at < #{endsAt}
               AND ends_at > #{startsAt}
               AND id <> COALESCE(#{excludeId}, -1)
            """)
    int countConflicts(
            @Param("hallId") long hallId,
            @Param("startsAt") LocalDateTime startsAt,
            @Param("endsAt") LocalDateTime endsAt,
            @Param("excludeId") Long excludeId);

    @Select("""
            SELECT COUNT(*)
              FROM screening
             WHERE hall_id = #{hallId}
               AND status <> 'CLOSED'
               AND starts_at > CURRENT_TIMESTAMP
            """)
    long countUpcomingByHall(@Param("hallId") long hallId);
}
