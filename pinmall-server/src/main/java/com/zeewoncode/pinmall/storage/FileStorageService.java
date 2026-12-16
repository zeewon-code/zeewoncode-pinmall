package com.zeewoncode.pinmall.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储业务接口
 */
public interface FileStorageService {

    /**
     * 上传图片，返回相对 URL
     */
    String upload(MultipartFile file, String scene);

    /**
     * 根据相对 URL 删除图片（可选实现）
     */
    void delete(String url);
}