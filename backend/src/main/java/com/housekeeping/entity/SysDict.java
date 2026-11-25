package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/**
 * 通用字典
 * 表：sys_dict
 */
@Data
@TableName("sys_dict")
public class SysDict {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String dictType;

    private String label;

    private String value;

    private Integer sort;
}
