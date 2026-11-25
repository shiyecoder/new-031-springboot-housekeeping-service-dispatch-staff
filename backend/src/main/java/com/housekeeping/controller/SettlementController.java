package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.SettlementService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 月度结算：列表、按月生成、标记已结算 */
@RestController
@RequestMapping("/api/settlement")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(settlementService.list(q));
    }

    @PostMapping("/generate")
    @RequireRole({"admin"})
    public R<Integer> generate(@RequestBody Map<String, Object> body) {
        return R.ok(settlementService.generate(ParamUtil.str(body.get("month"))));
    }

    @PutMapping("/{id}/settle")
    @RequireRole({"admin"})
    public R<Void> settle(@PathVariable Long id) {
        settlementService.settle(id);
        return R.ok();
    }
}
