package com.zeewoncode.pinmall.buyer.controller;

import com.zeewoncode.pinmall.storage.FileStorageService;
import com.zeewoncode.pinmall.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService fileStorageService;

    @PostMapping("/image")
    public Result<String> upload(@RequestParam("file") MultipartFile file,
                                 @RequestParam(defaultValue = "review") String scene) {
        return Result.success(fileStorageService.upload(file, scene));
    }
}