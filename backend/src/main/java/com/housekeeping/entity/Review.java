package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * 服务评价
 * 表：review
 */
@Data
@TableName("review")
public class Review {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long customerId;

    private Long housekeeperId;

    private Integer star;

    private String content;

    private String tags;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
