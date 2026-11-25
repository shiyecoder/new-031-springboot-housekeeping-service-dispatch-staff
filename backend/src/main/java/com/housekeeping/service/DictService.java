package com.housekeeping.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.housekeeping.entity.PriceRule;
import com.housekeeping.entity.SysDict;
import com.housekeeping.mapper.PriceRuleMapper;
import com.housekeeping.mapper.SysDictMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典服务。
 * 特殊类型 service_type 直接读价格表，保证「下拉选项」与「单价」永远一致。
 */
@Service
public class DictService {

    private final SysDictMapper dictMapper;
    private final PriceRuleMapper priceMapper;

    public DictService(SysDictMapper dictMapper, PriceRuleMapper priceMapper) {
        this.dictMapper = dictMapper;
        this.priceMapper = priceMapper;
    }

    public List<Map<String, Object>> items(String type) {
        List<Map<String, Object>> list = new ArrayList<>();
        if ("service_type".equals(type)) {
            for (PriceRule p : priceMapper.selectList(Wrappers.<PriceRule>lambdaQuery()
                    .eq(PriceRule::getStatus, 1).orderByAsc(PriceRule::getId))) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("label", p.getServiceType());
                m.put("value", p.getServiceType());
                m.put("unitPrice", p.getUnitPrice());
                m.put("minHours", p.getMinHours());
                m.put("remark", p.getRemark());
                list.add(m);
            }
            return list;
        }
        for (SysDict d : dictMapper.selectList(Wrappers.<SysDict>lambdaQuery()
                .eq(SysDict::getDictType, type).orderByAsc(SysDict::getSort))) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("label", d.getLabel());
            m.put("value", d.getValue());
            list.add(m);
        }
        return list;
    }
}
