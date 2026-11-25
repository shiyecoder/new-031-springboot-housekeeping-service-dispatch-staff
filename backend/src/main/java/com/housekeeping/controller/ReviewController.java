package com.housekeeping.controller;

import com.housekeeping.common.PageResult;
import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.ReviewService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 服务评价：列表、星级分布、客户提交评价 */
@RestController
@RequestMapping("/api/review")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/list")
    public R<PageResult<Map<String, Object>>> list(@RequestParam Map<String, Object> q) {
        return R.ok(reviewService.list(q));
    }

    @GetMapping("/distribution")
    public R<Map<String, Object>> distribution() {
        return R.ok(reviewService.distribution());
    }

    @PostMapping
    @RequireRole({"customer"})
    public R<Long> submit(@RequestBody Map<String, Object> body) {
        return R.ok(reviewService.submit(body));
    }
}
