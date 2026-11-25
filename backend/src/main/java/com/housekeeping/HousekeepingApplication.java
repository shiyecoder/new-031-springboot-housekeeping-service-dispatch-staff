package com.housekeeping;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 家政服务派单与人员信用管理系统启动类。
 * 通道 1：后端固定 8080（见 pipeline/RUN_PROMPT.md 通道表），数据库 new_031。
 */
@SpringBootApplication
@MapperScan("com.housekeeping.mapper")
public class HousekeepingApplication {

    public static void main(String[] args) {
        SpringApplication.run(HousekeepingApplication.class, args);
    }
}
