package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.ChangeService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 换人申请：客户提交、派单员处理 */
@RestController
@RequestMapping("/api/change")
public class ChangeController {

    private final ChangeService changeService;

    public ChangeController(ChangeService changeService) {
        this.changeService = changeService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(changeService.list(q));
    }

    @PostMapping
    @RequireRole({"customer"})
    public R<Long> submit(@RequestBody Map<String, Object> body) {
        return R.ok(changeService.submit(body));
    }

    @PutMapping("/{id}/handle")
    @RequireRole({"admin", "dispatcher"})
    public R<Void> handle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        changeService.handle(id, Boolean.TRUE.equals(body.get("pass")),
                ParamUtil.longVal(body.get("newHousekeeperId")), ParamUtil.str(body.get("remark")));
        return R.ok();
    }
}
