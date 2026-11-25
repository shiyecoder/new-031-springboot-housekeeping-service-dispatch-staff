package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/**
 * 服务价格体系
 * 表：price_rule
 */
@Data
@TableName("price_rule")
public class PriceRule {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String serviceType;

    private BigDecimal unitPrice;

    private Integer minHours;

    private Integer status;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
