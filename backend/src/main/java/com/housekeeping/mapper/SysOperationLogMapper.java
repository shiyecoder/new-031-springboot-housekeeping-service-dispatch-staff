package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.SysOperationLog;
import org.apache.ibatis.annotations.Mapper;

/** 后台写操作审计日志（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface SysOperationLogMapper extends BaseMapper<SysOperationLog> {
}
