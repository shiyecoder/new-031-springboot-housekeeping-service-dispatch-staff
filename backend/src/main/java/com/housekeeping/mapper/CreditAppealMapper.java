package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.CreditAppeal;
import org.apache.ibatis.annotations.Mapper;

/** 信用扣分申诉（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface CreditAppealMapper extends BaseMapper<CreditAppeal> {
}
