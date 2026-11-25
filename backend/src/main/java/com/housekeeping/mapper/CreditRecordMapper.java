package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.CreditRecord;
import org.apache.ibatis.annotations.Mapper;

/** 信用分变动流水（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface CreditRecordMapper extends BaseMapper<CreditRecord> {
}
