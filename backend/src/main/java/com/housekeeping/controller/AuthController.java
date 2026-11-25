package com.housekeeping.controller;

import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.service.AuthService;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 认证接口：登录、退出、当前用户、改资料、改密码、按角色取菜单。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** 账号密码登录，返回 JWT + 用户信息 + 权限点 */
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        return R.ok(authService.login(ParamUtil.str(body.get("username")), ParamUtil.str(body.get("password"))));
    }

    /** 退出登录：令牌加入黑名单，Redis 不可用时退化为进程内存储 */
    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request) {
        Object token = request.getAttribute("token");
        authService.logout(token == null ? null : String.valueOf(token));
        return R.ok();
    }

    @GetMapping("/profile")
    public R<Map<String, Object>> profile() {
        return R.ok(authService.profile());
    }

    @PutMapping("/profile")
    public R<Void> updateProfile(@RequestBody Map<String, Object> body) {
        authService.updateProfile(body);
        return R.ok();
    }

    @PutMapping("/password")
    public R<Void> password(@RequestBody Map<String, Object> body) {
        authService.changePassword(ParamUtil.str(body.get("oldPassword")), ParamUtil.str(body.get("newPassword")));
        return R.ok();
    }

    /** 当前角色可见菜单（顶级 -> 子菜单），前端据此渲染侧栏 */
    @GetMapping("/menus")
    public R<List<Map<String, Object>>> menus() {
        return R.ok(authService.menus());
    }
}
