package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.SysAdmin;
import com.carecompanion.entity.SysPermission;
import com.carecompanion.entity.SysRole;
import com.carecompanion.mapper.SysAdminMapper;
import com.carecompanion.mapper.SysAdminRoleMapper;
import com.carecompanion.mapper.SysPermissionMapper;
import com.carecompanion.mapper.SysRolePermissionMapper;
import com.carecompanion.mapper.SysRoleMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理员权限管理
 */
@Service
@RequiredArgsConstructor
public class AdminPermissionService {

    private static final long ROLE_SUPER = 1L;
    private static final long ROLE_ADMIN = 2L;
    private static final String CUSTOM_ROLE_PREFIX = "custom_";

    private final SysAdminMapper adminMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysAdminRoleMapper adminRoleMapper;
    private final PasswordEncoder passwordEncoder;

    public Page<Map<String, Object>> pageAdmins(int page, int size) {
        Page<SysAdmin> p = adminMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<SysAdmin>().orderByDesc(SysAdmin::getCreateTime));
        Page<Map<String, Object>> out = new Page<>(p.getCurrent(), p.getSize(), p.getTotal());
        out.setRecords(p.getRecords().stream().map(a -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", a.getId());
            row.put("username", a.getUsername());
            row.put("nickname", a.getNickname());
            row.put("status", a.getStatus());
            row.put("createTime", a.getCreateTime());
            List<SysRole> roles = roleMapper.listByAdminId(a.getId());
            row.put("roles", roles);
            row.put("roleNames", roles.stream().map(SysRole::getName).collect(Collectors.joining("、")));
            row.put("permissions", permissionCodesForAdmin(a.getId()));
            return row;
        }).collect(Collectors.toList()));
        return out;
    }

    public List<SysRole> listRoles() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>().orderByAsc(SysRole::getId));
    }

    /**
     * 平台仅内置超级管理员、普通管理员两角色，新建/分配管理员时可选列表
     */
    public List<SysRole> listAssignableRoles() {
        return roleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .in(SysRole::getId, ROLE_SUPER, ROLE_ADMIN)
                .orderByAsc(SysRole::getId));
    }

    /**
     * 配置角色、权限矩阵等（保留接口供超级管理员维护内置角色权限）
     */
    public void requireSuperAdmin(Long adminId) {
        if (adminId == null) {
            throw new BusinessException("未登录");
        }
        List<String> codes = permissionCodesForAdmin(adminId);
        if (!codes.contains("*")) {
            throw new BusinessException("仅超级管理员可操作");
        }
    }

    private void assertAssignableRoleIds(List<Long> roleIds) {
        if (roleIds == null) {
            return;
        }
        for (Long rid : roleIds) {
            if (rid == null) {
                continue;
            }
            if (rid != ROLE_SUPER && rid != ROLE_ADMIN) {
                throw new BusinessException("仅可选择超级管理员或普通管理员角色");
            }
        }
    }

    private boolean adminHasSuperRole(Long adminId) {
        return roleMapper.listByAdminId(adminId).stream().anyMatch(r -> r.getId() != null && r.getId() == ROLE_SUPER);
    }

    private void assertSuperAdminRemains() {
        long n = adminRoleMapper.countByRoleId(ROLE_SUPER);
        if (n < 1) {
            throw new BusinessException("系统至少需要一名超级管理员");
        }
    }

    // 创建\查看管理员专属角色，存放其个人权限。
    private SysRole getOrCreateCustomRole(Long adminId) {
        // 专属code
        String customCode = CUSTOM_ROLE_PREFIX + adminId;
        // 查询 该专属CODE是否已经存在
        SysRole existing = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, customCode));
        if (existing != null) {
            // 存在返回code
            return existing;
        }
        // 查询管理员信息
        SysAdmin a = adminMapper.selectById(adminId);

        String nick = (a != null && a.getNickname() != null && !a.getNickname().isBlank()) ? a.getNickname()
                : a.getUsername();
        SysRole r = new SysRole();
        r.setCode(customCode);
        r.setName(nick + "的专属角色");
        // 插入角色表
        roleMapper.insert(r);
        return r;
    }

    public List<Long> listPermissionIdsForAdmin(Long adminId) {
        SysRole customRole = getOrCreateCustomRole(adminId);
        return rolePermissionMapper.listPermissionIdsByRoleId(customRole.getId());
    }

    /**
     * 更新管理员权限
     *
     * @param operatorAdminId
     * @param adminId
     * @param permissionIds
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateAdminPermissions(Long operatorAdminId, Long adminId, List<Long> permissionIds) {
        // 判断是否是超级管理员
        requireSuperAdmin(operatorAdminId);

        SysAdmin a = adminMapper.selectById(adminId);
        if (a == null) {
            throw new BusinessException("管理员不存在");
        }
        if (adminHasSuperRole(adminId)) {
            throw new BusinessException("超级管理员拥有全部权限，无需单独设置");
        }
        // 1. 获取/创建专属角色
        SysRole customRole = getOrCreateCustomRole(adminId);
        // 2. 删除管理员的所有角色绑定
        adminRoleMapper.deleteByAdminId(adminId);
        // 3. 重新绑定到专属角色
        adminRoleMapper.insert(adminId, customRole.getId());
        // 4. 删除专属角色的所有权限绑定
        rolePermissionMapper.deleteByRoleId(customRole.getId());
        // 5. 重新绑定权限
        if (permissionIds != null) {
            for (Long pid : permissionIds) {
                if (pid == null) {
                    continue;
                }
                SysPermission p = permissionMapper.selectById(pid);
                if (p == null) {
                    throw new BusinessException("权限不存在 id=" + pid);
                }
                if ("*".equals(p.getCode())) {
                    throw new BusinessException("不能给非超级管理员分配全部权限");
                }
                // 6. 插入权限绑定
                rolePermissionMapper.insert(customRole.getId(), pid);
            }
        }
    }

    public List<SysPermission> listPermissions() {
        return permissionMapper.selectList(new LambdaQueryWrapper<SysPermission>().orderByAsc(SysPermission::getId));
    }

    /**
     * 当前管理员拥有的权限码（含 * 表示全部）
     */
    public List<String> permissionCodesForAdmin(Long adminId) {
        List<String> codes = permissionMapper.listCodesByAdminId(adminId);
        if (codes == null || codes.isEmpty()) {
            return List.of();
        }
        return codes.stream().distinct().sorted().collect(Collectors.toList());
    }

    public List<Long> listPermissionIdsForRole(Long roleId) {
        return rolePermissionMapper.listPermissionIdsByRoleId(roleId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRolePermissions(Long operatorAdminId, Long roleId, List<Long> permissionIds) {
        requireSuperAdmin(operatorAdminId);
        if (roleId == null || roleId == ROLE_SUPER) {
            throw new BusinessException("内置超级管理员角色权限不可修改");
        }
        if (roleId == ROLE_ADMIN) {
            throw new BusinessException("普通管理员角色权限由系统固定，不可在此修改");
        }
        rolePermissionMapper.deleteByRoleId(roleId);
        if (permissionIds != null) {
            for (Long pid : permissionIds) {
                if (pid == null) {
                    continue;
                }
                SysPermission p = permissionMapper.selectById(pid);
                if (p == null) {
                    throw new BusinessException("权限不存在 id=" + pid);
                }
                rolePermissionMapper.insert(roleId, pid);
            }
        }
    }

    @Transactional
    public void createAdmin(String username, String password, String nickname, List<Long> roleIds,
            List<Long> permissionIds) {
        // 判断用户名是否重复
        Long cnt = adminMapper.selectCount(new LambdaQueryWrapper<SysAdmin>().eq(SysAdmin::getUsername, username));
        if (cnt != null && cnt > 0) {
            throw new BusinessException("用户名已存在");
        }
        // 验证角色是否合法
        assertAssignableRoleIds(roleIds);

        SysAdmin a = new SysAdmin();
        a.setUsername(username);
        a.setPassword(passwordEncoder.encode(password));
        a.setNickname(nickname == null ? "" : nickname);
        a.setStatus(1);
        adminMapper.insert(a);
        // 判断是否为超级管理员
        boolean isSuper = roleIds != null && roleIds.contains(ROLE_SUPER);
        if (isSuper) {
            // 如果是SUPER就直接绑定，不需要单独分配权限
            adminRoleMapper.insert(a.getId(), ROLE_SUPER);
        } else {
            // 1. 创建、查询管理员专属角色，存放其个人权限。
            SysRole customRole = getOrCreateCustomRole(a.getId());
            // 2. 给管理员绑定这个专属角色
            adminRoleMapper.insert(a.getId(), customRole.getId());// 管理员角色
            // 3. 分配勾选的权限 插入管理员角色-权限关联表
            if (permissionIds != null && !permissionIds.isEmpty()) {
                for (Long pid : permissionIds) {
                    if (pid == null)
                        continue;
                    // 查权限是否存在
                    SysPermission p = permissionMapper.selectById(pid);
                    // 不允许分配 * 全部权限
                    if (p != null && !"*".equals(p.getCode())) {
                        rolePermissionMapper.insert(customRole.getId(), pid);
                    }
                }
            }
        }

    }

    /**
     * 删除管理员
     * （可用校验是否扇自己）
     *
     * @param id
     * @param currentAdminId
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAdmin(Long id, Long currentAdminId) {
        if (Objects.equals(id, currentAdminId)) {
            throw new BusinessException("不能删除当前登录账号");
        }
        SysAdmin a = adminMapper.selectById(id);
        if (a == null) {
            throw new BusinessException("管理员不存在");
        }
        if ("admin".equalsIgnoreCase(a.getUsername())) {
            throw new BusinessException("不能删除内置超级管理员");
        }
        if (adminHasSuperRole(id) && adminRoleMapper.countByRoleId(ROLE_SUPER) <= 1) {
            throw new BusinessException("不能删除唯一的超级管理员");
        }
        // 查询唯一身份角色
        String customCode = CUSTOM_ROLE_PREFIX + id;
        SysRole customRole = roleMapper.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, customCode));
        if (customRole != null) {
            rolePermissionMapper.deleteByRoleId(customRole.getId());
            roleMapper.deleteById(customRole.getId());
        }
        adminRoleMapper.deleteByAdminId(id);
        adminMapper.deleteById(id);
    }

    public void resetAdminPassword(Long id, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new BusinessException("新密码至少6位");
        }
        SysAdmin a = adminMapper.selectById(id);
        if (a == null) {
            throw new BusinessException("管理员不存在");
        }
        a.setPassword(passwordEncoder.encode(newPassword));
        adminMapper.updateById(a);
    }

    @Transactional(rollbackFor = Exception.class)
    public void createRole(Long operatorAdminId, String code, String name) {
        requireSuperAdmin(operatorAdminId);
        if (code == null || code.isBlank() || name == null || name.isBlank()) {
            throw new BusinessException("角色编码与名称不能为空");
        }
        Long c = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, code.trim()));
        if (c != null && c > 0) {
            throw new BusinessException("角色编码已存在");
        }
        SysRole r = new SysRole();
        r.setCode(code.trim());
        r.setName(name.trim());
        roleMapper.insert(r);
    }

    public void updateRole(Long operatorAdminId, Long id, String code, String name) {
        requireSuperAdmin(operatorAdminId);
        SysRole r = roleMapper.selectById(id);
        if (r == null) {
            throw new BusinessException("角色不存在");
        }
        if (code != null && !code.isBlank() && !code.trim().equals(r.getCode())) {
            Long c = roleMapper.selectCount(new LambdaQueryWrapper<SysRole>().eq(SysRole::getCode, code.trim()));
            if (c != null && c > 0) {
                throw new BusinessException("角色编码已存在");
            }
            r.setCode(code.trim());
        }
        if (name != null && !name.isBlank()) {
            r.setName(name.trim());
        }
        roleMapper.updateById(r);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long operatorAdminId, Long id) {
        requireSuperAdmin(operatorAdminId);
        if (id != null && id == ROLE_SUPER) {
            throw new BusinessException("不能删除内置超级管理员角色");
        }
        if (id != null && id == ROLE_ADMIN) {
            throw new BusinessException("不能删除内置普通管理员角色");
        }
        if (adminRoleMapper.countByRoleId(id) > 0) {
            throw new BusinessException("仍有管理员绑定该角色");
        }
        rolePermissionMapper.deleteByRoleId(id);
        roleMapper.deleteById(id);
    }

    @Transactional
    public void updateAdminRoles(Long adminId, List<Long> roleIds) {
        SysAdmin a = adminMapper.selectById(adminId);
        if (a == null) {
            throw new BusinessException("管理员不存在");
        }
        assertAssignableRoleIds(roleIds);
        boolean wasSuper = adminHasSuperRole(adminId);
        adminRoleMapper.deleteByAdminId(adminId);
        if (roleIds == null || roleIds.isEmpty()) {
            adminRoleMapper.insert(adminId, ROLE_ADMIN);
        } else {
            for (Long rid : roleIds) {
                if (rid != null) {
                    adminRoleMapper.insert(adminId, rid);
                }
            }
        }
        assertSuperAdminRemains();
        if (wasSuper && !adminHasSuperRole(adminId) && "admin".equalsIgnoreCase(a.getUsername())) {
            throw new BusinessException("不能取消内置账号的超级管理员角色");
        }
    }

    @Data
    public static class CreateAdminBody {
        private String username;
        private String password;
        private String nickname;
        private List<Long> roleIds;
        private List<Long> permissionIds;
    }

    @Data
    public static class UpdateRolesBody {
        private List<Long> roleIds;
    }

    @Data
    public static class UpdatePermissionsBody {
        private List<Long> permissionIds;
    }

    @Data
    public static class ResetPasswordBody {
        private String newPassword;
    }

    @Data
    public static class RoleBody {
        private String code;
        private String name;
    }
}
