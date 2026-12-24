package com.taskflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskflow.common.R;
import com.taskflow.entity.SysUser;
import com.taskflow.mapper.SysUserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;
    private final SysUserMapper userMapper;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, SysUserMapper userMapper, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!StringUtils.hasText(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        JwtUtil.JwtPayload payload;
        try {
            payload = jwtUtil.parseToken(authorization.substring(BEARER_PREFIX.length()).trim());
        } catch (JwtException | IllegalArgumentException exception) {
            writeError(response, HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录");
            return;
        }

        SysUser user = userMapper.selectById(payload.userId());
        if (user == null) {
            writeError(response, HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录");
            return;
        }
        if (!Integer.valueOf(1).equals(user.getStatus())) {
            writeError(response, HttpStatus.UNAUTHORIZED, "账号已被禁用，请重新登录");
            return;
        }

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRole());
            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()));
            var authentication = new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), R.error(status.value(), message));
    }
}
