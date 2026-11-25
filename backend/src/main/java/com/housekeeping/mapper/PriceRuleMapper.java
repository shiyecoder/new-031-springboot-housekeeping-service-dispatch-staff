package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.PriceRule;
import org.apache.ibatis.annotations.Mapper;

/** 服务价格体系（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface PriceRuleMapper extends BaseMapper<PriceRule> {
}
