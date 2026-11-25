package com.housekeeping.controller;

import com.housekeeping.common.*;
import com.housekeeping.service.CreditService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 信用体系：流水、手工调整、申诉提交与复核、分值分布 */
@RestController
@RequestMapping("/api/credit")
public class CreditController {

    private final CreditService creditService;

    public CreditController(CreditService creditService) {
        this.creditService = creditService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(creditService.list(q));
    }

    @GetMapping("/distribution")
    @RequireRole({"admin", "dispatcher"})
    public R<List<Map<String, Object>>> distribution() {
        return R.ok(creditService.distribution());
    }

    @PostMapping("/adjust")
    @RequireRole({"admin", "dispatcher"})
    @LogOperation(module = "信用", action = "手工调整信用分")
    public R<Map<String, Object>> adjust(@RequestBody Map<String, Object> body) {
        return R.ok(creditService.adjust(body));
    }

    @GetMapping("/appeal/list")
    public R<PageResult<Map<String, Object>>> appealList(@RequestParam Map<String, Object> q) {
        return R.ok(creditService.appealList(q));
    }

    @PostMapping("/appeal")
    @RequireRole({"housekeeper"})
    @LogOperation(module = "信用", action = "提交扣分申诉")
    public R<Long> appeal(@RequestBody Map<String, Object> body) {
        return R.ok(creditService.submitAppeal(body));
    }

    @PutMapping("/appeal/{id}/handle")
    @RequireRole({"admin"})
    @LogOperation(module = "信用", action = "复核申诉")
    public R<Void> handle(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        creditService.handleAppeal(id, Boolean.TRUE.equals(body.get("pass")), ParamUtil.str(body.get("reply")));
        return R.ok();
    }
}
