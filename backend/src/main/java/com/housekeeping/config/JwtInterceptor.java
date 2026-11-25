package com.housekeeping.config;

import com.housekeeping.common.BizException;
import com.housekeeping.common.JwtUtil;
import com.housekeeping.common.RequireRole;
import com.housekeeping.common.TokenStore;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.SysRole;
import com.housekeeping.entity.SysUser;
import com.housekeeping.mapper.SysRoleMapper;
import com.housekeeping.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.jsonwebtoken.Claims;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 认证 + 授权拦截器。
 * 1) 校验 Authorization: Bearer <token>
 * 2) 校验令牌是否已退出（黑名单）
 * 3) 解析 @RequireRole，角色不符返回 403
 */
@Component
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final TokenStore tokenStore;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;

    public JwtInterceptor(JwtUtil jwtUtil, TokenStore tokenStore,
                          SysUserMapper userMapper, SysRoleMapper roleMapper) {
        this.jwtUtil = jwtUtil;
        this.tokenStore = tokenStore;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        String header = request.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ")
                ? header.substring(7).trim() : null;
        if (token == null || token.isEmpty()) {
            throw new BizException(401, "未登录，请先登录");
        }
        if (tokenStore.isBlacklisted(token)) {
            throw new BizException(401, "登录已失效，请重新登录");
        }
        Claims claims = jwtUtil.parse(token);
        if (claims == null) {
            throw new BizException(401, "登录已过期，请重新登录");
        }

        Long userId = Long.valueOf(claims.getSubject());
        SysUser user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(401, "账号不存在或已禁用");
        }

        UserContext.LoginUser login = new UserContext.LoginUser();
        login.setUserId(user.getId());
        login.setUsername(user.getUsername());
        login.setRealName(user.getRealName());
        login.setRoleCode(user.getRoleCode());
        SysRole role = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getCode, user.getRoleCode()).last("limit 1"));
        login.setPermissions(role == null || role.getPermissions() == null
                ? Collections.emptyList()
                : Arrays.asList(role.getPermissions().replaceAll("[\\[\\]\"]", "").split(",")));
        UserContext.set(login);
        request.setAttribute("token", token);

        HandlerMethod hm = (HandlerMethod) handler;
        RequireRole rr = hm.getMethodAnnotation(RequireRole.class);
        if (rr == null) {
            rr = hm.getBeanType().getAnnotation(RequireRole.class);
        }
        if (rr != null) {
            List<String> allowed = Arrays.asList(rr.value());
            if (!allowed.contains(user.getRoleCode())) {
                throw new BizException(403, "当前角色无权访问该功能");
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
