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
}

