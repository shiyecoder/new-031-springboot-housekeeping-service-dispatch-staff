package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;

/** 角色与权限点（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {
}
