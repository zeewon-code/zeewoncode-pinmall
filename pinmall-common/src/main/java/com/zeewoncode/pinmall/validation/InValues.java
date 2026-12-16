package com.zeewoncode.pinmall.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
/**
 * 自定义校验注解：限制整型字段的取值必须落在允许的值列表中
 */
@Constraint(validatedBy = InValuesValidator.class)
public @interface InValues {
    String message() default "取值不合法";
    int[] value();                          // 允许的值列表
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}