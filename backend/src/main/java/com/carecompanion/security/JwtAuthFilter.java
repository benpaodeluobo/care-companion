package com.carecompanion.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;

import io.jsonwebtoken.Claims;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {
    //每个请求只执行一次
    private final JwtUtil jwtUtil;

    /**
     * 管理员前端每次请求都会被此第一个拦截
     *
     * @param request
     * @param response
     * @param chain
     * @throws ServletException
     * @throws IOException
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        //1、截取token
        String token = resolveJwtFromRequest(request);
        if (StringUtils.hasText(token)) {
            try {
                //2、判断是否过期
                Claims claims = jwtUtil.parse(token);
                //3、提取 role：admin 和 uid:1
                String role = claims.get(JwtUtil.CLAIM_ROLE, String.class);
                Long uid = parseUidClaim(claims);

                if (uid == null && claims.getSubject() != null) {
                    uid = Long.parseLong(claims.getSubject());
                }
                if (role == null || uid == null) {
                    SecurityContextHolder.clearContext();
                    chain.doFilter(request, response);
                    return;
                }
                // 4、构建 Spring Security 的 Authentication 对象
                String authority = "ROLE_" + role;// ROLE_ADMIN
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        uid,// principal = 用户ID
                        null,// credentials = null（JWT无密码）
                        Collections.singletonList(new SimpleGrantedAuthority(authority)));// ROLE_ADMIN
                auth.setDetails(Collections.singletonMap("role", role));
                // 5、存入SecurityContextHolder（当前线程ThreadLocal）
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (Exception ignored) {
                // Token无效则清空
                SecurityContextHolder.clearContext();
            }
        }
        // 6、放行到下一个过滤器
        chain.doFilter(request, response);
    }

    /**
     * Authorization: Bearer &lt;jwt&gt;；部分小程序/客户端对标准头处理异常，同时支持 X-Access-Token 传裸 JWT。
     */
    static String resolveJwtFromRequest(HttpServletRequest request) {
        // 标准 Authorization: Bearer <token>
        String h = request.getHeader("Authorization");
        if (StringUtils.hasText(h)) {
            int idx = h.indexOf(' ');
            if (idx > 0) {
                String scheme = h.substring(0, idx).trim();
                String value = h.substring(idx + 1).trim();
                if ("Bearer".equalsIgnoreCase(scheme) && StringUtils.hasText(value)) {
                    return value;
                }
            }
        }
//        自定义头 X-Access-Token
        String x = request.getHeader("X-Access-Token");
        if (!StringUtils.hasText(x)) {
            x = request.getHeader("X-Pv-Token");
        }
        return StringUtils.hasText(x) ? x.trim() : null;
    }

    /**
     * JWT 数字 claim 常被反序列化为 Integer，直接取 Long.class 可能为 null
     */
    private static Long parseUidClaim(Claims claims) {
        Object raw = claims.get(JwtUtil.CLAIM_UID);
        if (raw instanceof Number) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof String) {
            try {
                return Long.parseLong((String) raw);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return claims.get(JwtUtil.CLAIM_UID, Long.class);
    }
}
