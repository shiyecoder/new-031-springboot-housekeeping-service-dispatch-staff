package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * 信用扣分申诉
 * 表：credit_appeal
 */
@Data
@TableName("credit_appeal")
public class CreditAppeal {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long creditRecordId;

    private Long housekeeperId;

    private String reason;

    private Integer status;

    private String reply;

    private Long handlerId;

    private LocalDateTime applyTime;

    private LocalDateTime handleTime;
}
