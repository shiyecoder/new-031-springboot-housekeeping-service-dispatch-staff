package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.ComplaintService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 投诉工单：列表、客户提交、派单员处理 */
@RestController
@RequestMapping("/api/complaint")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(complaintService.list(q));
    }

    @PostMapping
    @RequireRole({"customer"})
    public R<Long> submit(@RequestBody Map<String, Object> body) {
        return R.ok(complaintService.submit(body));
    }

    @PutMapping("/{id}/handle")
    @RequireRole({"admin", "dispatcher"})
    public R<Void> handle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        complaintService.handle(id, ParamUtil.intVal(body.get("status")), ParamUtil.str(body.get("result")));
        return R.ok();
    }
}
