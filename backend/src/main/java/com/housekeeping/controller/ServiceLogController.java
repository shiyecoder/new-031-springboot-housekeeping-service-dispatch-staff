package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.entity.ServiceLog;
import com.housekeeping.service.ServiceLogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 打卡记录：列表、按订单查询、补充异常说明 */
@RestController
@RequestMapping("/api/servicelog")
public class ServiceLogController {

    private final ServiceLogService logService;

    public ServiceLogController(ServiceLogService logService) {
        this.logService = logService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(logService.list(q));
    }

    @GetMapping("/order/{orderId}")
    public R<List<ServiceLog>> byOrder(@PathVariable Long orderId) {
        return R.ok(logService.byOrder(orderId));
    }

    @PutMapping("/{id}/abnormal")
    @RequireRole({"admin", "dispatcher", "housekeeper"})
    public R<Void> note(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object note = body.get("note");
        logService.noteAbnormal(id, note == null ? null : String.valueOf(note));
        return R.ok();
    }
}
