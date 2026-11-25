package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/**
 * 月度结算单
 * 表：settlement
 */
@Data
@TableName("settlement")
public class Settlement {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String month;

    private Long housekeeperId;

    private Integer orderCount;

    private BigDecimal totalAmount;

    private BigDecimal commission;

    private BigDecimal settleAmount;

    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
