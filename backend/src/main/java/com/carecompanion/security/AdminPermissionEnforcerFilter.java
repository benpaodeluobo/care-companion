package com.carecompanion.security;

import com.carecompanion.service.AdminPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端接口：在 JWT 认证通过后，按 sys_role_permission 校验细粒度权限码。
 */
@Component
@RequiredArgsConstructor
public class AdminPermissionEnforcerFilter extends OncePerRequestFilter {

    private final AdminPermissionService permissionService;

    private static final Map<String, String> PATH_PREFIX_TO_PERM = new HashMap<>();
    private static final Map<String, String> PATH_PREFIX_TO_WRITE_PERM = new HashMap<>();

    static {
        PATH_PREFIX_TO_PERM.put("/admin/dashboard", "admin:dashboard");
        PATH_PREFIX_TO_PERM.put("/admin/user", "admin:user");
        PATH_PREFIX_TO_PERM.put("/admin/provider", "admin:provider");
        PATH_PREFIX_TO_PERM.put("/admin/service-type", "admin:service");
        PATH_PREFIX_TO_PERM.put("/admin/order", "admin:order");
        PATH_PREFIX_TO_PERM.put("/admin/review", "admin:review");
        PATH_PREFIX_TO_PERM.put("/admin/coupon", "admin:coupon");
        PATH_PREFIX_TO_PERM.put("/admin/finance", "admin:finance");
        PATH_PREFIX_TO_PERM.put("/admin/config", "admin:config");
        // 与「系统配置」页内公告/FAQ/帮助等共用同一权限，避免拆成两项
        PATH_PREFIX_TO_PERM.put("/admin/content", "admin:config");
        PATH_PREFIX_TO_PERM.put("/admin/message", "admin:message");
        PATH_PREFIX_TO_PERM.put("/admin/log", "admin:log");
        PATH_PREFIX_TO_PERM.put("/admin/permission", "admin:permission");
        PATH_PREFIX_TO_PERM.put("/admin/admin-account", "admin:admin_manage");

        // 操作级权限（写操作）；为兼容旧角色，未配置 write 时可退化到页面级权限
        PATH_PREFIX_TO_WRITE_PERM.put("/admin/order", "admin:order:write");
        PATH_PREFIX_TO_WRITE_PERM.put("/admin/finance", "admin:finance:write");
        PATH_PREFIX_TO_WRITE_PERM.put("/admin/permission", "admin:permission:write");
        PATH_PREFIX_TO_WRITE_PERM.put("/admin/admin-account", "admin:admin_manage");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
//          SecurityContextHolder 取出 JwtAuthFilter 存入的认证信息
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }
        // 判断是否是管理员
        boolean isAdmin = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ADMIN"::equals);
        //、不是管理员直接放行
        if (!isAdmin) {
            chain.doFilter(request, response);
            return;
        }

        String ctx = request.getContextPath() == null ? "" : request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.startsWith(ctx) ? uri.substring(ctx.length()) : uri;

        if (!path.startsWith("/admin/") || path.startsWith("/admin/auth")) {
            chain.doFilter(request, response);
            return;
        }

        String required = resolveByPrefix(PATH_PREFIX_TO_PERM, path);
        if (required == null) {
            writeJson(response, 403, "无访问权限（未配置接口权限映射）");
            return;
        }

        Object principal = auth.getPrincipal();
        if (!(principal instanceof Long)) {
            chain.doFilter(request, response);
            return;
        }
        Long adminId = (Long) principal;
        // 查数据库获取该管理员的权限列表，校验是否拥有所需权限
        List<String> codes = permissionService.permissionCodesForAdmin(adminId);

        if (codes.contains("*")) {
            chain.doFilter(request, response);
            return;
        }
        if (!codes.contains(required)) {
            writeJson(response, 403, "无权限：" + required);
            return;
        }

        String writeRequired = resolveWritePerm(request.getMethod(), path);
        if (writeRequired != null && !codes.contains(writeRequired)) {
            writeJson(response, 403, "无权限：" + writeRequired);
            return;
        }
        chain.doFilter(request, response);
    }

    private static String resolveWritePerm(String method, String path) {
        if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
            return null;
        }
        return resolveByPrefix(PATH_PREFIX_TO_WRITE_PERM, path);
    }

    private static String resolveByPrefix(Map<String, String> mapping, String path) {
        for (Map.Entry<String, String> e : mapping.entrySet()) {
            if (path.startsWith(e.getKey())) {
                return e.getValue();
            }
        }
        return null;
    }

    private static void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String body = "{\"code\":" + status + ",\"message\":\"" + escape(message) + "\",\"data\":null}";
        response.getWriter().write(body);
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
