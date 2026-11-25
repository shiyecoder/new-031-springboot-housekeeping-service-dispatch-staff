package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.entity.SysNotice;
import com.housekeeping.service.NoticeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 公告：列表、最新三条、保存、发布/下线 */
@RestController
@RequestMapping("/api/notice")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping("/list")
    public R<PageResult<SysNotice>> list(@RequestParam Map<String, Object> q) {
        return R.ok(noticeService.list(q));
    }

    @GetMapping("/latest")
    public R<List<SysNotice>> latest() {
        return R.ok(noticeService.latest());
    }

    @PostMapping
    @RequireRole({"admin"})
    public R<Long> save(@RequestBody Map<String, Object> body) {
        return R.ok(noticeService.save(body));
    }

    @PutMapping("/{id}/publish")
    @RequireRole({"admin"})
    public R<Void> publish(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        noticeService.publish(id, ParamUtil.intVal(body.get("status")));
        return R.ok();
    }
}
