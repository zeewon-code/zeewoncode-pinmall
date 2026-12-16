package com.zeewoncode.pinmall;

import com.zeewoncode.pinmall.utils.FullBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication(scanBasePackages = "com.zeewoncode")
@MapperScan("com.zeewoncode.pinmall.mapper")
@ComponentScan(basePackages = "com.zeewoncode", nameGenerator = FullBeanNameGenerator.class)
/**
 * 拼商城后端服务启动类，负责扫描 Mapper、组件并引导 Spring Boot 应用启动
 */
public class PinMallServerApplication {

	/**
	 * 应用入口，启动 Spring Boot 容器
	 *
	 * @param args 命令行启动参数
	 */
	public static void main(String[] args) {
		SpringApplication.run(PinMallServerApplication.class, args);
	}

}
