package com.housekeeping.common;

import lombok.Data;

import java.util.List;

/**
 * 当前登录人上下文（ThreadLocal）。
 * 拦截器认证通过后写入，请求结束时清理，防止线程复用污染。
 */
public class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        LoginUser u = HOLDER.get();
        if (u == null) {
            throw new BizException(401, "未登录或登录已过期");
        }
        return u;
    }

    public static LoginUser getOrNull() {
        return HOLDER.get();
    }

    public static Long userId() {
        return get().getUserId();
    }

    public static String roleCode() {
        return get().getRoleCode();
    }

    public static void clear() {
        HOLDER.remove();
    }

    @Data
    public static class LoginUser {
        private Long userId;
        private String username;
        private String realName;
        private String roleCode;
        private List<String> permissions;
    }
}
