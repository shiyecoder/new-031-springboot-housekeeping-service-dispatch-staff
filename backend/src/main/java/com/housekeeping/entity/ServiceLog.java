package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/**
 * 上下户打卡
 * 表：service_log
 */
@Data
@TableName("service_log")
public class ServiceLog {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private LocalDateTime checkIn;

    private LocalDateTime checkOut;

    private String location;

    private Integer distanceM;

    private Integer abnormal;

    private String abnormalNote;

    private BigDecimal actualHours;

    private String beforePhoto;

    private String afterPhoto;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
