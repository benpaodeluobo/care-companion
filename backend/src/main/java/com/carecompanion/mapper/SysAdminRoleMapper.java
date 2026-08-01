package com.carecompanion.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysAdminRoleMapper {

    @Insert("INSERT INTO sys_admin_role (admin_id, role_id) VALUES (#{adminId}, #{roleId})")
    int insert(@Param("adminId") Long adminId, @Param("roleId") Long roleId);

    @Delete("DELETE FROM sys_admin_role WHERE admin_id = #{adminId}")
    int deleteByAdminId(@Param("adminId") Long adminId);

    @Select("SELECT COUNT(*) FROM sys_admin_role WHERE role_id = #{roleId}")
    long countByRoleId(@Param("roleId") Long roleId);
}
