package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * 信用分变动流水
 * 表：credit_record
 */
@Data
@TableName("credit_record")
public class CreditRecord {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long housekeeperId;

    private Integer type;

    private Integer scoreChange;

    private String reason;

    private Integer scoreAfter;

    private Long orderId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
