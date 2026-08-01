package com.carecompanion.config;

import com.carecompanion.entity.OperationLog;
import com.carecompanion.entity.SysAdmin;
import com.carecompanion.mapper.OperationLogMapper;
import com.carecompanion.mapper.SysAdminMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 管理端写操作落库 operation_log（排除登录与手动写日志接口）。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AdminMutationLogAspect {

    private static final int DETAIL_MAX = 1500;

    private final OperationLogMapper operationLogMapper;
    private final SysAdminMapper sysAdminMapper;

    @Pointcut("within(com.carecompanion.controller.admin..*) && (" +
            "@annotation(org.springframework.web.bind.annotation.PostMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PutMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.DeleteMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PatchMapping))")
    public void adminMutations() {
    }

    @Around("adminMutations() && !execution(* com.carecompanion.controller.admin.AdminAuthController.login(..)) " +
            "&& !within(com.carecompanion.controller.admin.AdminLogController)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        Throwable err = null;
        Object out = null;
        try {
            out = pjp.proceed();
            return out;
        } catch (Throwable t) {
            err = t;
            throw t;
        } finally {
            try {
                persist(pjp, err);
            } catch (Exception e) {
                log.debug("admin op log skip: {}", e.getMessage());
            }
        }
    }

    private void persist(ProceedingJoinPoint pjp, Throwable err) {
        Object principal = Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(a -> a.getPrincipal())
                .orElse(null);
        if (!(principal instanceof Long)) {
            return;
        }
        Long adminId = (Long) principal;
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return;
        }
        HttpServletRequest req = attrs.getRequest();
        String uri = req.getRequestURI();
        String method = req.getMethod();
        MethodSignature ms = (MethodSignature) pjp.getSignature();
        Method m = ms.getMethod();
        String httpAnnot = "";
        if (m.isAnnotationPresent(PostMapping.class)) httpAnnot = "POST";
        else if (m.isAnnotationPresent(PutMapping.class)) httpAnnot = "PUT";
        else if (m.isAnnotationPresent(DeleteMapping.class)) httpAnnot = "DELETE";
        else if (m.isAnnotationPresent(PatchMapping.class)) httpAnnot = "PATCH";

        String action = httpAnnot + " " + m.getName();
        String detail = uri;
        String qs = req.getQueryString();
        if (qs != null && !qs.isEmpty()) {
            detail += "?" + qs;
        }
        if (err != null) {
            String em = err.getMessage() == null ? err.getClass().getSimpleName() : err.getMessage();
            detail += " | 失败: " + em;
        } else {
            detail += " | 成功";
        }
        if (detail.length() > DETAIL_MAX) {
            detail = detail.substring(0, DETAIL_MAX);
        }

        OperationLog row = new OperationLog();
        row.setAdminId(adminId);
        SysAdmin adm = sysAdminMapper.selectById(adminId);
        row.setAdminName(adm == null ? "" : Optional.ofNullable(adm.getNickname()).orElse("") + "(" + adm.getUsername() + ")");
        row.setModule(moduleLabel(uri));
        row.setAction(action);
        row.setDetail(detail);
        row.setIp(clientIp(req));
        row.setCreateTime(LocalDateTime.now());
        operationLogMapper.insert(row);
    }

    private static String clientIp(HttpServletRequest req) {
        String x = req.getHeader("X-Forwarded-For");
        if (x != null && !x.isEmpty()) {
            return x.split(",")[0].trim();
        }
        return Optional.ofNullable(req.getRemoteAddr()).orElse("");
    }

    private static String moduleLabel(String uri) {
        if (uri == null) return "管理端";
        if (uri.contains("/admin/user")) return "用户管理";
        if (uri.contains("/admin/provider")) return "服务人员";
        if (uri.contains("/admin/review")) return "评价管理";
        if (uri.contains("/admin/order")) return "订单管理";
        if (uri.contains("/admin/coupon")) return "优惠券";
        if (uri.contains("/admin/finance")) return "财务";
        if (uri.contains("/admin/content")) return "内容配置";
        if (uri.contains("/admin/config")) return "系统配置";
        if (uri.contains("/admin/message")) return "消息模板";
        if (uri.contains("/admin/permission")) return "权限管理";
        if (uri.contains("/admin/service-type")) return "服务类型";
        if (uri.contains("/admin/dashboard")) return "仪表盘";
        return "管理端";
    }
}
