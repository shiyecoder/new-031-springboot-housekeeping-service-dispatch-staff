package com.housekeeping.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 分页插件：所有列表接口都走后端分页，size 上限 100（由 Service 层裁剪）。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pager = new PaginationInnerInterceptor(DbType.MYSQL);
        pager.setMaxLimit(100L);
        pager.setOverflow(false);
        interceptor.addInnerInterceptor(pager);
        return interceptor;
    }
}
