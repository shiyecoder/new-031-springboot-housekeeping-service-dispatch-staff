package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.Complaint;
import org.apache.ibatis.annotations.Mapper;

/** 投诉工单（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface ComplaintMapper extends BaseMapper<Complaint> {
}
