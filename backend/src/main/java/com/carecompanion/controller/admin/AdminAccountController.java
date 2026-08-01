package com.carecompanion.controller.admin;

import com.carecompanion.common.api.R;
import com.carecompanion.entity.SysPermission;
import com.carecompanion.entity.SysRole;
import com.carecompanion.service.AdminPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 超级管理员专用：管理员账号 CRUD。权限码 {@code admin:admin_manage}（超级管理员通过 {@code *} 满足）。
 */
@RestController
@RequestMapping("/admin/admin-account")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminPermissionService permissionService;

    @GetMapping("/page")
    public R<?> page(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "14") int size) {
        return R.ok(permissionService.pageAdmins(page, size));
    }

    /**
     * 新建管理员时可绑定的角色：仅超级管理员、普通管理员
     */
    @GetMapping("/roles")
    public R<List<SysRole>> assignableRoles() {
        return R.ok(permissionService.listAssignableRoles());
    }

    @GetMapping("/permissions")
    public R<List<SysPermission>> availablePermissions() {
//        排除*权限
        return R.ok(permissionService.listPermissions().stream()
                .filter(p -> !"*".equals(p.getCode()))
                .collect(java.util.stream.Collectors.toList()));
    }

    @PostMapping
    public R<?> create(@RequestBody AdminPermissionService.CreateAdminBody body) {
        permissionService.createAdmin(body.getUsername(), body.getPassword(), body.getNickname(), body.getRoleIds(), body.getPermissionIds());
        return R.ok();
    }

    @PutMapping("/{id}/roles")
    public R<?> updateRoles(@PathVariable Long id, @RequestBody AdminPermissionService.UpdateRolesBody body) {
        permissionService.updateAdminRoles(id, body.getRoleIds());
        return R.ok();
    }

    /**
     * 加载已有权限
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}/permissions")
    public R<List<Long>> adminPermissions(@PathVariable Long id) {
        return R.ok(permissionService.listPermissionIdsForAdmin(id));
    }

    /**
     * 更改管理员权限
     *
     * @param id
     * @param body
     * @param auth
     * @return
     */
    @PutMapping("/{id}/permissions")
    public R<?> updateAdminPermissions(@PathVariable Long id, @RequestBody AdminPermissionService.UpdatePermissionsBody body, Authentication auth) {
        permissionService.updateAdminPermissions((Long) auth.getPrincipal(), id, body.getPermissionIds());
        return R.ok();
    }


    @DeleteMapping("/{id}")
    public R<?> delete(@PathVariable Long id, Authentication auth) {
        permissionService.deleteAdmin(id, (Long) auth.getPrincipal());
        return R.ok();
    }


    @PutMapping("/{id}/password")
    public R<?> resetPassword(@PathVariable Long id, @RequestBody AdminPermissionService.ResetPasswordBody body) {
        permissionService.resetAdminPassword(id, body.getNewPassword());
        return R.ok();
    }
}
