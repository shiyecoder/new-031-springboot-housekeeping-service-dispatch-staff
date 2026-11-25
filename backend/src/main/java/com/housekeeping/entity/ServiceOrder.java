package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
/**
 * 上门服务订单
 * 表：service_order
 */
@Data
@TableName("service_order")
public class ServiceOrder {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long customerId;

    private Long housekeeperId;

    private String serviceType;

    private Integer duration;

    private String address;

    private BigDecimal lat;

    private BigDecimal lng;

    private BigDecimal amount;

    private Integer status;

    private LocalDate appointDate;

    private LocalTime appointStart;

    private Long slotId;

    private Integer dispatchType;

    private String dispatchRemark;

    private String cancelReason;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
