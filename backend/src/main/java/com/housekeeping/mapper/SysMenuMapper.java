package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;

/** 菜单（按角色动态下发）（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {
}
