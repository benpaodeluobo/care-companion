package com.carecompanion.config;

import com.carecompanion.security.AdminPermissionEnforcerFilter;
import com.carecompanion.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final AdminPermissionEnforcerFilter adminPermissionEnforcerFilter;

//    SecurityConfig 搭建过滤器链
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf().disable()
                .cors().configurationSource(cors())
                .and()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)// 无状态，不用Session
                .and()
                .authorizeRequests()
                .antMatchers("/admin/auth/**").permitAll()
                .antMatchers("/api/admin/auth/**").permitAll()
                .antMatchers("/client/auth/**").permitAll()
                .antMatchers("/api/client/auth/**").permitAll()
                .antMatchers("/provider/auth/**").permitAll()
                .antMatchers("/api/provider/auth/**").permitAll()
                .antMatchers("/client/home/**").permitAll()
                .antMatchers("/api/client/home/**").permitAll()
                .antMatchers("/client/coupon/grab/list").permitAll()
                .antMatchers("/api/client/coupon/grab/list").permitAll()
                .antMatchers("/client/faq/**").permitAll()
                .antMatchers("/api/client/faq/**").permitAll()
                .antMatchers("/client/help/**").permitAll()
                .antMatchers("/api/client/help/**").permitAll()
                .antMatchers(HttpMethod.GET, "/client/service-type/*/items").permitAll()
                .antMatchers(HttpMethod.GET, "/api/client/service-type/*/items").permitAll()
                .antMatchers(HttpMethod.GET, "/files/**").permitAll()
                .antMatchers(HttpMethod.GET, "/api/files/**").permitAll()
                .antMatchers("/client/pay/alipay/notify").permitAll()
                .antMatchers("/api/client/pay/alipay/notify").permitAll()
                .antMatchers(HttpMethod.GET, "/client/pay/alipay/form-page/**").permitAll()
                .antMatchers(HttpMethod.GET, "/api/client/pay/alipay/form-page/**").permitAll()
                .antMatchers(HttpMethod.GET, "/client/pay/alipay/return").permitAll()
                .antMatchers(HttpMethod.GET, "/api/client/pay/alipay/return").permitAll()
                .antMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                .antMatchers(HttpMethod.GET, "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .antMatchers("/admin/**").hasRole("ADMIN")
                .antMatchers("/api/admin/**").hasRole("ADMIN")
                .antMatchers("/client/**").hasRole("USER")
                .antMatchers("/api/client/**").hasRole("USER")
                .antMatchers("/provider/**").hasRole("PROVIDER")
                .antMatchers("/api/provider/**").hasRole("PROVIDER")
                .anyRequest().authenticated()
                .and()
                .exceptionHandling()
                .authenticationEntryPoint(apiAuthenticationEntryPoint())
                .accessDeniedHandler(apiAccessDeniedHandler())
                .and()
//               JwtAuthFilter 插到 UsernamePasswordAuthenticationFilter 之前
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
//                权限校验过滤器放在 JwtAuthFilter 之后
                .addFilterAfter(adminPermissionEnforcerFilter, JwtAuthFilter.class);
        return http.build();
    }

    /** 未登录访问受保护接口：返回 JSON 401（小程序可据此清 token 重新登录） */
    @Bean
    public AuthenticationEntryPoint apiAuthenticationEntryPoint() {
        return new AuthenticationEntryPoint() {
            @Override
            public void commence(HttpServletRequest request, HttpServletResponse response,
                                 AuthenticationException authException) throws IOException {
                writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, "未登录或登录已失效，请重新登录");
            }
        };
    }

    /** 已登录但角色/权限不足 */
    @Bean
    public AccessDeniedHandler apiAccessDeniedHandler() {
        return (request, response, accessDeniedException) ->
                writeJson(response, HttpServletResponse.SC_FORBIDDEN, "无权限访问该资源");
    }

    private static void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String body = "{\"code\":" + status + ",\"message\":\"" + escapeJson(message) + "\",\"data\":null}";
        response.getWriter().write(body);
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /**
     * 跨域请求配置
     * @return
     */
    @Bean
    public CorsConfigurationSource cors() {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOriginPatterns(List.of("*"));//—允许任意域名
        c.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));//允许请求方法
        c.setAllowedHeaders(List.of("*"));//允许任意请求头
        c.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
        s.registerCorsConfiguration("/**", c);
        return s;
    }
}
