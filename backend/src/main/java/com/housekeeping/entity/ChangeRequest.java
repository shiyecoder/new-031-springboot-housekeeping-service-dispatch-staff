package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * 换人申请
 * 表：change_request
 */
@Data
@TableName("change_request")
public class ChangeRequest {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long customerId;

    private Long housekeeperId;

    private Long newHousekeeperId;

    private String reason;

    private Integer status;

    private Long handleBy;

    private LocalDateTime handleTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
