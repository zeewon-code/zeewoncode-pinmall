package com.zeewoncode.pinmall.utils;

import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.AnnotationBeanNameGenerator;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
/**
 * 自定义 Spring Bean 命名生成器
 * 使用全限定类名（包名 + 类名）作为 Bean 名称，彻底防止多模块同名类冲突
 */
public class FullBeanNameGenerator extends AnnotationBeanNameGenerator {

    /**
     * 生成 Bean 名称：优先使用注解（如 @Service("xxx")）显式指定的名称，未指定时返回全限定类名
     *
     * @param definition Bean 定义
     * @param registry   Bean 定义注册表
     * @return Bean 名称
     */
    @Override
    public String generateBeanName(BeanDefinition definition, BeanDefinitionRegistry registry) {
        // 1. 如果开发者手动指定了 @Service("xxx")，优先尊重开发者的手动命名
        if (definition instanceof AnnotatedBeanDefinition annotated) {
            String beanName = determineBeanNameFromAnnotation(annotated);
            if (beanName != null && !beanName.isEmpty()) {
                return beanName;
            }
        }

        // 2. 否则，使用全限定类名（如 com.xxx.a.controller.UserController）
        return definition.getBeanClassName();
    }
}
