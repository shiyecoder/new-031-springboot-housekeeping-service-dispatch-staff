package com.housekeeping.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * 统一上传记录
 * 表：sys_file
 */
@Data
@TableName("sys_file")
public class SysFile {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String bizType;

    private String originName;

    private String storagePath;

    private Long fileSize;

    private String mimeType;

    private Long uploaderId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
