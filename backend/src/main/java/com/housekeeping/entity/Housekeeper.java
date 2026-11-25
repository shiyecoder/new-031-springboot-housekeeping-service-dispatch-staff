package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
/**
 * 阿姨档案
 * 表：housekeeper
 */
@Data
@TableName("housekeeper")
public class Housekeeper {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String name;

    private String phone;

    private String skills;

    private String healthCert;

    private String photo;

    private Integer experienceYears;

    private Integer creditScore;

    private Integer status;

    private String intro;

    private String serviceArea;

    private BigDecimal lat;

    private BigDecimal lng;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
