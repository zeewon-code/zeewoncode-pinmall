package com.zeewoncode.pinmall.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * InValues 注解的校验实现：按注解声明的允许值列表做取值校验
 */
public class InValuesValidator implements ConstraintValidator<InValues, Integer> {
    /** 允许的取值集合，初始化时由注解声明转换而来 */
    private Set<Integer> allowed;

    /**
     * 初始化校验器：把注解上声明的允许取值转为集合，避免每次校验重复转换
     *
     * @param anno InValues 注解实例
     */
    @Override
    public void initialize(InValues anno) {
        allowed = Arrays.stream(anno.value()).boxed().collect(Collectors.toSet());
    }

    /**
     * 校验取值是否在允许范围内（null 视为通过，交由 @NotNull 处理）
     *
     * @param v   待校验的整型值
     * @param ctx 校验上下文
     * @return 取值合法返回 true
     */
    @Override
    public boolean isValid(Integer v, ConstraintValidatorContext ctx) {
        return v == null || allowed.contains(v);   // null 交给 @NotNull 管
    }
}