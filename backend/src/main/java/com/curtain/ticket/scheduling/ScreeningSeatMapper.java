package com.curtain.ticket.scheduling;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ScreeningSeatMapper extends BaseMapper<ScreeningSeat> {

    @Update("""
            UPDATE screening_seat
               SET status = 'HELD', hold_token = #{token}, hold_expires_at = #{expiresAt},
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND id = #{seatId}
               AND status = 'AVAILABLE'
            """)
    int markHeld(
            @Param("screeningId") long screeningId,
            @Param("seatId") long seatId,
            @Param("token") String token,
            @Param("expiresAt") LocalDateTime expiresAt);

    @Update("""
            UPDATE screening_seat
               SET status = 'AVAILABLE', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND hold_token = #{token}
            """)
    int releaseHold(@Param("screeningId") long screeningId, @Param("token") String token);

    @Update("""
            <script>
            UPDATE screening_seat
               SET status = 'SOLD', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND status = 'HELD'
               AND hold_token = #{token}
               AND id IN
               <foreach collection="seatIds" item="seatId" open="(" separator="," close=")">
                 #{seatId}
               </foreach>
            </script>
            """)
    int markSoldFromHold(
            @Param("screeningId") long screeningId,
            @Param("token") String token,
            @Param("seatIds") List<Long> seatIds);

    @Update("""
            UPDATE screening_seat
               SET status = 'SOLD', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND hold_token = #{token}
            """)
    int markSold(@Param("screeningId") long screeningId, @Param("token") String token);

    @Update("""
            <script>
            UPDATE screening_seat
               SET status = 'SOLD', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND id IN
               <foreach collection="seatIds" item="seatId" open="(" separator="," close=")">
                 #{seatId}
               </foreach>
               AND status IN ('HELD', 'SOLD')
            </script>
            """)
    int markSoldBySeatIds(
            @Param("screeningId") long screeningId,
            @Param("seatIds") List<Long> seatIds);

    @Update("""
            <script>
            UPDATE screening_seat
               SET status = 'AVAILABLE', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE screening_id = #{screeningId}
               AND status = 'SOLD'
               AND id IN
               <foreach collection="seatIds" item="seatId" open="(" separator="," close=")">
                 #{seatId}
               </foreach>
            </script>
            """)
    int releaseSoldBySeatIds(
            @Param("screeningId") long screeningId,
            @Param("seatIds") List<Long> seatIds);

    @Update("""
            UPDATE screening_seat
               SET status = 'AVAILABLE', hold_token = NULL, hold_expires_at = NULL,
                   version = version + 1
             WHERE status = 'HELD'
               AND hold_expires_at < #{now}
            """)
    int releaseExpired(@Param("now") LocalDateTime now);

    List<ScreeningSeat> selectByScreeningId(@Param("screeningId") long screeningId);
}

