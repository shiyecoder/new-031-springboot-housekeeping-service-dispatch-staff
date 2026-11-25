package com.housekeeping.controller;

import com.housekeeping.common.*;
import com.housekeeping.entity.PriceRule;
import com.housekeeping.service.SystemService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 系统管理：账号、角色、菜单分配、操作日志、价格体系。
 * 这些接口只对管理员开放（角色分配菜单是最高危操作）。
 */
@RestController
@RequestMapping("/api/system")
@RequireRole({"admin"})
public class SystemController {

    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping("/users")
    public R<PageResult<Map<String, Object>>> users(@RequestParam Map<String, Object> q) {
        return R.ok(systemService.users(q));
    }

    @PostMapping("/users")
    @LogOperation(module = "系统", action = "保存账号")
    public R<Long> saveUser(@RequestBody Map<String, Object> body) {
        return R.ok(systemService.saveUser(body));
    }

    @PutMapping("/users/{id}/status")
    @LogOperation(module = "系统", action = "启用/禁用账号")
    public R<Void> toggle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        systemService.toggleUser(id, ParamUtil.intVal(body.get("status")));
        return R.ok();
    }

    @PutMapping("/users/{id}/reset")
    @LogOperation(module = "系统", action = "重置密码")
    public R<Void> reset(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        systemService.resetPassword(id, ParamUtil.str(body.get("password")));
        return R.ok();
    }

    @GetMapping("/roles")
    public R<List<Map<String, Object>>> roles() {
        return R.ok(systemService.roles());
    }

    /** 分配菜单候选：assignable=1 才返回，「菜单管理」被隐藏 */
    @GetMapping("/menus")
    public R<List<Map<String, Object>>> menus(@RequestParam(required = false, defaultValue = "1") Integer assignable) {
        return R.ok(systemService.menus(assignable));
    }

    @PutMapping("/roles/{id}/menus")
    @LogOperation(module = "系统", action = "为角色分配菜单")
    public R<Void> assignMenus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object raw = body.get("menuIds");
        List<Long> ids = new java.util.ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                Long v = ParamUtil.longVal(o);
                if (v != null) {
                    ids.add(v);
                }
            }
        }
        systemService.assignMenus(id, ids);
        return R.ok();
    }

    @GetMapping("/logs")
    public R<PageResult<Map<String, Object>>> logs(@RequestParam Map<String, Object> q) {
        return R.ok(systemService.oplogs(q));
    }

    @GetMapping("/prices")
    public R<List<PriceRule>> prices() {
        return R.ok(systemService.prices());
    }

    @PostMapping("/prices")
    @LogOperation(module = "系统", action = "保存价格")
    public R<Void> savePrice(@RequestBody Map<String, Object> body) {
        systemService.savePrice(body);
        return R.ok();
    }
}
