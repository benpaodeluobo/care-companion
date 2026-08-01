package com.carecompanion.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.SysAdmin;
import com.carecompanion.entity.SysRole;
import com.carecompanion.mapper.SysAdminMapper;
import com.carecompanion.mapper.SysRoleMapper;
import com.carecompanion.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理管理员
 */
@Service
@RequiredArgsConstructor
public class AdminAuthService {
    private final SysAdminMapper mapper;
    private final SysRoleMapper roleMapper;
    private final AdminPermissionService permissionService;
    private final PasswordEncoder encoder;
    private final JwtUtil jwtUtil;
    private final FileUploadService fileUploadService;
    /**
     * 管理员登录
     * @param username 账号
     * @param password 密码
     * @return 登录成功返回JWT、管理员ID、用户名、昵称、头像、角色、权限集合
     */
    public Map<String, Object> login(String username, String password) {
        // 1. 根据用户名查管理员
        SysAdmin a = mapper.selectOne(new LambdaQueryWrapper<SysAdmin>().eq(SysAdmin::getUsername, username));
        if (a == null || !encoder.matches(password, a.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }
        if (a.getStatus() != 1) throw new BusinessException("账号已禁用");
        // 2. 查管理员有哪些专属角色
        List<SysRole> roles = roleMapper.listByAdminId(a.getId());

        Map<String, Object> m = new HashMap<>();
        // 3. 封装返回给前端：JWT、管理员ID、用户名、昵称、头像、角色、权限集合
        m.put("token", jwtUtil.createToken("ADMIN", a.getId()));
        m.put("adminId", a.getId());
        m.put("username", a.getUsername());
        m.put("nickname", a.getNickname());
        m.put("avatar", a.getAvatar() == null ? "" : a.getAvatar());
//        
        m.put("permissions", permissionService.permissionCodesForAdmin(a.getId()));
        m.put("roles", roles);
        m.put("roleNames", roles.stream().map(SysRole::getName).collect(Collectors.joining("、")));

        return m;
    }

    public String updateAvatar(Long adminId, MultipartFile file) throws IOException {

        SysAdmin a = mapper.selectById(adminId);
        if (a == null) {
            throw new BusinessException("账号不存在");
        }
        String path = fileUploadService.store(file, "admin-avatar");
        a.setAvatar(path);
        mapper.updateById(a);
        return path;
    }

    public Map<String, Object> profile(Long adminId) {
        // 1. 根据ID查管理员
        SysAdmin a = mapper.selectById(adminId);
        if (a == null) {
            throw new BusinessException("账号不存在");
        }
        // 2. 查角色
        List<SysRole> roles = roleMapper.listByAdminId(adminId);
        // 3. 封装返回给前端：用户名、昵称、头像、角色、权限集合
        Map<String, Object> m = new HashMap<>();
        m.put("id", a.getId());
        m.put("username", a.getUsername());
        m.put("nickname", a.getNickname() != null && !a.getNickname().isEmpty() ? a.getNickname() : a.getUsername());
        m.put("avatar", a.getAvatar() == null ? "" : a.getAvatar());
        m.put("roles", roles);
        m.put("roleNames", roles.stream().map(SysRole::getName).collect(Collectors.joining("、")));
        m.put("permissions", permissionService.permissionCodesForAdmin(adminId));
        return m;
    }
}
