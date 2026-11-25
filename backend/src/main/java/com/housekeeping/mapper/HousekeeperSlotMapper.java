package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.HousekeeperSlot;
import org.apache.ibatis.annotations.Mapper;

/** 阿姨可服务时段（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface HousekeeperSlotMapper extends BaseMapper<HousekeeperSlot> {
}
