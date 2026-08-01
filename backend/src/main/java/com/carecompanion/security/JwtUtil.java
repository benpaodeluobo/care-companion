package com.carecompanion.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    @Value("${carecompanion.jwt.secret}")
    private String secret;
    @Value("${carecompanion.jwt.expire-hours:72}")
    private long expireHours;

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_UID = "uid";

    private SecretKey key() {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            byte[] padded = new byte[32];
            System.arraycopy(bytes, 0, padded, 0, Math.min(bytes.length, 32));
            bytes = padded;
        }
        return Keys.hmacShaKeyFor(bytes.length >= 32 ? bytes : java.util.Arrays.copyOf(bytes, 32));
    }

    /**
     * 创建JWT
     * @param role 角色
     * @param uid 用户ID
     * @return JWT
     */
    public String createToken(String role, Long uid) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .claim(CLAIM_ROLE, role)//role ：ADMIN 
                .claim(CLAIM_UID, uid)// uid ：1
                .setSubject(String.valueOf(uid))// 主题，用户ID
                .setIssuedAt(new Date(now))// 签发时间
                .setExpiration(new Date(now + expireHours * 3600_000L))// 过期时间，当前时间 + 72 * 3600_000L
                .signWith(key())
                .compact();
    }

    /**
     * 解析JWT
     * @param token JWT
     * @return 解析后的JWT
     */
    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key()).build()
                .parseClaimsJws(token).getBody();
    }
}
