package com.curtain.ticket.coupon;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CouponTemplateMapper extends BaseMapper<CouponTemplate> {

    @Update("""
            UPDATE coupon_template
               SET remaining_stock = remaining_stock - 1
             WHERE id = #{templateId}
               AND status = 'ACTIVE'
               AND remaining_stock > 0
            """)
    int decreaseStock(@Param("templateId") long templateId);

    @Update("""
            UPDATE coupon_template
               SET remaining_stock = LEAST(total_stock, remaining_stock + 1)
             WHERE id = #{templateId}
            """)
    int restoreStock(@Param("templateId") long templateId);
}
