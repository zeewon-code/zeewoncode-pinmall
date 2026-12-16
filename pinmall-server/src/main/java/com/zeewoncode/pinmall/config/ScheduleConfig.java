package com.zeewoncode.pinmall.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 定时任务调度配置，开启注解式定时任务支持
 */
@Configuration
@EnableScheduling
public class ScheduleConfig {
}
