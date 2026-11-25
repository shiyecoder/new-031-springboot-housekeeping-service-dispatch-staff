package com.housekeeping.controller;

import com.housekeeping.common.*;
import com.housekeeping.service.OrderService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 服务订单：列表/详情/下单/派单/上下户打卡/取消/强制完成/时间线。
 * 状态流转与校验全部在 Service 层，Controller 只做协议转换。
 */
@RestController
@RequestMapping("/api/order")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(orderService.list(q));
    }

    @GetMapping("/{id}")
    public R<Map<String, Object>> detail(@PathVariable Long id) {
        return R.ok(orderService.detail(id));
    }

    @PostMapping
    @RequireRole({"customer"})
    @LogOperation(module = "订单", action = "创建订单")
    public R<Map<String, Object>> create(@RequestBody Map<String, Object> body) {
        return R.ok(orderService.create(body));
    }

    @PutMapping("/{id}/assign")
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "派单", action = "指派阿姨")
    public R<Void> assign(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        orderService.assign(id, body);
        return R.ok();
    }

    @PostMapping("/{id}/checkin")
    @RequireRole({"admin", "dispatcher", "housekeeper"})
    @LogOperation(module = "打卡", action = "上户打卡")
    public R<Map<String, Object>> checkin(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(orderService.checkin(id, body));
    }

    @PostMapping("/{id}/checkout")
    @RequireRole({"admin", "dispatcher", "housekeeper"})
    @LogOperation(module = "打卡", action = "离户打卡")
    public R<Map<String, Object>> checkout(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(orderService.checkout(id, body));
    }

    @PutMapping("/{id}/cancel")
    @LogOperation(module = "订单", action = "取消订单")
    public R<Void> cancel(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        orderService.cancel(id, body == null ? null : ParamUtil.str(body.get("reason")));
        return R.ok();
    }

    @PutMapping("/{id}/complete")
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "订单", action = "强制完成")
    public R<Void> complete(@PathVariable Long id) {
        orderService.complete(id);
        return R.ok();
    }

    @GetMapping("/{id}/timeline")
    public R<List<Map<String, Object>>> timeline(@PathVariable Long id) {
        return R.ok(orderService.timeline(id));
    }
}
