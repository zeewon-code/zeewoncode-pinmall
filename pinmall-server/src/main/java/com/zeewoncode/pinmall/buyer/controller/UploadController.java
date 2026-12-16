package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.storage.FileStorageService;
import com.zeewoncode.pinmall.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * C 端文件上传接口：目前仅提供图片上传，返回可访问的图片 URL
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    /** 文件存储服务 */
    private final FileStorageService fileStorageService;

    /**
     * 上传图片
     *
     * @param file  上传的图片文件
     * @param scene 业务场景标识，用于区分存储目录，默认 review（评价）
     * @return 图片访问地址
     */
    @PostMapping("/image")
    public Result<String> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(defaultValue = "review") String scene) {
        return Result.success(fileStorageService.upload(file, scene));
    }
}