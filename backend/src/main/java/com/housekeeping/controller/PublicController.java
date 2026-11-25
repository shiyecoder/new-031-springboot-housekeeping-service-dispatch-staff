package com.housekeeping.controller;

import com.housekeeping.common.R;
import com.housekeeping.service.DictService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 公共接口：字典（登录页/下单页都要用，免登录）与公告。
 */
@RestController
@RequestMapping("/api")
public class PublicController {

    private final DictService dictService;

    public PublicController(DictService dictService) {
        this.dictService = dictService;
    }

    /** 按类型取字典项；登录页展示服务类型价格也需要，故放行 */
    @GetMapping("/dict/{type}")
    public R<List<Map<String, Object>>> dict(@PathVariable String type) {
        return R.ok(dictService.items(type));
    }
}
