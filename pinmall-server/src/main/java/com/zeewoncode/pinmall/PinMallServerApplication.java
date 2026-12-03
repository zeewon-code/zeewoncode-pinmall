package com.zeewoncode.pinmall;

import com.zeewoncode.pinmall.utils.FullBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication(scanBasePackages = "com.zeewoncode")
@MapperScan("com.zeewoncode.pinmall.mapper")
@ComponentScan(basePackages = "com.zeewoncode", nameGenerator = FullBeanNameGenerator.class)
public class PinMallServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(PinMallServerApplication.class, args);
	}

}
