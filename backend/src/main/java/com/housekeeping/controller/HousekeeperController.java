package com.housekeeping.controller;

import com.housekeeping.common.*;
import com.housekeeping.entity.Housekeeper;
import com.housekeeping.service.HousekeeperService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 阿姨档案与档期。
 * 档案维护限管理员/派单员；查看日历阿姨本人也可（/mine 先取本人档案 ID）。
 */
@RestController
@RequestMapping("/api/housekeeper")
public class HousekeeperController {

    private final HousekeeperService housekeeperService;

    public HousekeeperController(HousekeeperService housekeeperService) {
        this.housekeeperService = housekeeperService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(housekeeperService.list(q));
    }

    /** 阿姨端：当前账号关联的档案 */
    @GetMapping("/mine")
    @RequireRole({"housekeeper"})
    public R<Map<String, Object>> mine() {
        return R.ok(housekeeperService.toVo(housekeeperService.mine(), true));
    }

    @GetMapping("/{id}")
    public R<Map<String, Object>> detail(@PathVariable Long id) {
        return R.ok(housekeeperService.detail(id));
    }

    @PostMapping
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "档案", action = "新增阿姨")
    public R<Long> create(@RequestBody Map<String, Object> body) {
        return R.ok(housekeeperService.create(body));
    }

    @PutMapping("/{id}")
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "档案", action = "编辑阿姨")
    public R<Void> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        housekeeperService.update(id, body);
        return R.ok();
    }

    @PutMapping("/{id}/audit")
    @RequireRole({"admin"})
    @LogOperation(module = "档案", action = "审核阿姨")
    public R<Void> audit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        housekeeperService.audit(id, Boolean.TRUE.equals(body.get("pass")), ParamUtil.str(body.get("remark")));
        return R.ok();
    }

    @PutMapping("/{id}/status")
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "档案", action = "变更阿姨状态")
    public R<Void> status(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        housekeeperService.changeStatus(id, ParamUtil.intVal(body.get("status")));
        return R.ok();
    }

    /** 档期：id 传 0 时取当前登录阿姨本人 */
    @GetMapping("/{id}/calendar")
    public R<List<Map<String, Object>>> calendar(@PathVariable Long id,
                                                 @RequestParam(required = false) String month) {
        Long hkId = (id == null || id == 0) ? housekeeperService.mine().getId() : id;
        return R.ok(housekeeperService.calendar(hkId, month, true));
    }

    @PostMapping("/{id}/calendar")
    @RequireRole({"admin", "dispatcher", "housekeeper"})
    @LogOperation(module = "档期", action = "新增可服务时段")
    public R<Integer> addSlot(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long hkId = (id == null || id == 0) ? housekeeperService.mine().getId() : id;
        return R.ok(housekeeperService.addSlots(hkId, body));
    }

    @DeleteMapping("/slot/{slotId}")
    @LogOperation(module = "档期", action = "删除空闲档期")
    public R<Void> deleteSlot(@PathVariable Long slotId) {
        housekeeperService.deleteSlot(slotId);
        return R.ok();
    }

    /** 派单下拉：只返回可派单的阿姨（信用分达标 + 状态正常） */
    @GetMapping("/options")
    @RequireRole({"admin", "dispatcher"})
    public R<List<Map<String, Object>>> options() {
        Map<String, Object> q = new LinkedHashMap<>();
        q.put("page", 1);
        q.put("size", 100);
        q.put("status", 1);
        q.put("minCredit", 60);
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> m : housekeeperService.list(q).getRecords()) {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("id", m.get("id"));
            o.put("name", m.get("name"));
            o.put("skills", m.get("skills"));
            o.put("creditScore", m.get("creditScore"));
            list.add(o);
        }
        return R.ok(list);
    }
}
