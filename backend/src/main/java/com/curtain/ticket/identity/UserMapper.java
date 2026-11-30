package com.curtain.ticket.identity;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<AppUser> {

    @Select("""
            SELECT r.code
              FROM role r
              JOIN user_role ur ON ur.role_id = r.id
             WHERE ur.user_id = #{userId}
            """)
    List<String> findRoleCodes(@Param("userId") long userId);

    @Insert("""
            INSERT INTO user_role (user_id, role_id)
            SELECT #{userId}, id
              FROM role
             WHERE code = #{roleCode}
            """)
    int addRole(@Param("userId") long userId, @Param("roleCode") String roleCode);
}

