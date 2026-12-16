package com.zeewoncode.pinmall.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 文件上传配置，绑定 app.upload 前缀的配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    /** 本地存储根目录 */
    private String dir = "./uploads";

    /** 对外访问前缀 */
    private String urlPrefix = "/uploads";

    /** 单文件最大字节数 */
    private long maxSize = 5 * 1024 * 1024;

    /** 允许的扩展名 */
    private List<String> allowedExt = List.of("jpg", "jpeg", "png", "webp", "gif");
}