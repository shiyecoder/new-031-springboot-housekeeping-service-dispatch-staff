package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
/**
 * 阿姨可服务时段
 * 表：housekeeper_slot
 */
@Data
@TableName("housekeeper_slot")
public class HousekeeperSlot {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long housekeeperId;

    private LocalDate workDate;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer status;

    private Long orderId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
