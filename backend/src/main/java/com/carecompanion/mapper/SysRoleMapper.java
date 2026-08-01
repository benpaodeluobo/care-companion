package com.carecompanion.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.carecompanion.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    @Select("SELECT r.id, r.code, r.name FROM sys_role r "
            + "INNER JOIN sys_admin_role ar ON r.id = ar.role_id WHERE ar.admin_id = #{adminId}")
    List<SysRole> listByAdminId(@Param("adminId") Long adminId);
}
