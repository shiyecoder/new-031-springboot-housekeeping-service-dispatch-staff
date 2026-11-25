package com.housekeeping.controller;

import com.housekeeping.common.ParamUtil;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.DispatchService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 智能派单：按技能/档期/距离/信用分给出候选阿姨 */
@RestController
@RequestMapping("/api/dispatch")
public class DispatchController {

    private final DispatchService dispatchService;

    public DispatchController(DispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @GetMapping("/match")
    @RequireRole({"admin", "dispatcher"})
    public R<List<Map<String, Object>>> match(@RequestParam(required = false) String serviceType,
                                              @RequestParam(required = false) String date,
                                              @RequestParam(required = false) String address,
                                              @RequestParam(required = false) Integer duration) {
        return R.ok(dispatchService.match(serviceType, ParamUtil.date(date), address, duration));
    }
}
