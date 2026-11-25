package com.housekeeping.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.housekeeping.entity.Review;
import org.apache.ibatis.annotations.Mapper;

/** 服务评价（单表 CRUD 走 BaseMapper，复杂统计在 Service 内拼条件） */
@Mapper
public interface ReviewMapper extends BaseMapper<Review> {
}
