package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    @Select("SELECT DISTINCT p.code FROM sys_permission p "
            + "INNER JOIN sys_role_permission rp ON p.id = rp.permission_id "
            + "INNER JOIN sys_admin_role ar ON rp.role_id = ar.role_id "
            + "WHERE ar.admin_id = #{adminId}")
    List<String> listCodesByAdminId(@Param("adminId") Long adminId);
}
