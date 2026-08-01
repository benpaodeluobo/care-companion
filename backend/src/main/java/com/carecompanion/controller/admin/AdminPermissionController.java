package com.carecompanion.controller.admin;

import com.carecompanion.common.api.R;
import com.carecompanion.service.AdminPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 管理员权限管理
 */
@RestController
@RequestMapping("/admin/permission")
@RequiredArgsConstructor
public class AdminPermissionController {

    private final AdminPermissionService permissionService;

    @GetMapping("/admin/page")
    public R<?> adminPage(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size) {
        return R.ok(permissionService.pageAdmins(page, size));
    }

    @GetMapping("/roles")
    public R<?> roles() {
        return R.ok(permissionService.listRoles());
    }

    @GetMapping("/permissions")
    public R<?> permissions() {
        return R.ok(permissionService.listPermissions());
    }

    @PostMapping("/admin")
    public R<?> createAdmin(@RequestBody AdminPermissionService.CreateAdminBody body) {
        permissionService.createAdmin(body.getUsername(), body.getPassword(), body.getNickname(), body.getRoleIds(), body.getPermissionIds());
        return R.ok();
    }

    @PutMapping("/admin/{id}/roles")
    public R<?> updateRoles(@PathVariable Long id, @RequestBody AdminPermissionService.UpdateRolesBody body) {
        permissionService.updateAdminRoles(id, body.getRoleIds());
        return R.ok();
    }

    @DeleteMapping("/admin/{id}")
    public R<?> deleteAdmin(@PathVariable Long id, Authentication auth) {
        permissionService.deleteAdmin(id, (Long) auth.getPrincipal());
        return R.ok();
    }

    @PutMapping("/admin/{id}/password")
    public R<?> resetAdminPassword(@PathVariable Long id, @RequestBody AdminPermissionService.ResetPasswordBody body) {
        permissionService.resetAdminPassword(id, body.getNewPassword());
        return R.ok();
    }

    @PostMapping("/role")
    public R<?> createRole(Authentication auth, @RequestBody AdminPermissionService.RoleBody body) {
        permissionService.createRole((Long) auth.getPrincipal(), body.getCode(), body.getName());
        return R.ok();
    }

    @PutMapping("/role/{id}")
    public R<?> updateRole(Authentication auth, @PathVariable Long id, @RequestBody AdminPermissionService.RoleBody body) {
        permissionService.updateRole((Long) auth.getPrincipal(), id, body.getCode(), body.getName());
        return R.ok();
    }

    @DeleteMapping("/role/{id}")
    public R<?> deleteRole(Authentication auth, @PathVariable Long id) {
        permissionService.deleteRole((Long) auth.getPrincipal(), id);
        return R.ok();
    }

    @GetMapping("/role/{id}/permissions")
    public R<List<Long>> rolePermissionIds(@PathVariable Long id) {
        return R.ok(permissionService.listPermissionIdsForRole(id));
    }

    @PutMapping("/role/{id}/permissions")
    public R<?> saveRolePermissions(Authentication auth, @PathVariable Long id, @RequestBody Map<String, List<Long>> body) {
        permissionService.updateRolePermissions((Long) auth.getPrincipal(), id, body.get("permissionIds"));
        return R.ok();
    }
}
