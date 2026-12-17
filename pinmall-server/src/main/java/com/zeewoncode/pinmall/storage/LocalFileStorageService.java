package com.zeewoncode.pinmall.storage;

import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import com.zeewoncode.pinmall.config.UploadProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 本地磁盘文件存储实现：按 场景 / 日期 分目录保存图片，并返回可访问的相对 URL
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalFileStorageService implements FileStorageService {

    /** 允许上传的业务场景集合 */
    private static final Set<String> ALLOWED_SCENES =
            Set.of("review", "product", "sku", "shop", "avatar");

    /** 文件上传配置 */
    private final UploadProperties properties;

    /**
     * 保存图片到本地：校验场景、大小、类型与扩展名后按 场景/日期 落盘
     *
     * @param file  上传的图片文件
     * @param scene 业务场景，如 product / avatar
     * @return 可直接访问的图片 URL
     */
    @Override
    public String upload(MultipartFile file, String scene) {
        if (file == null || file.isEmpty()) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "图片文件不能为空");
        }
        if (!ALLOWED_SCENES.contains(scene)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "不支持的图片场景");
        }
        if (file.getSize() > properties.getMaxSize()) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "图片大小不能超过5MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "只能上传图片文件");
        }

        String original = file.getOriginalFilename();
        int dot = original == null ? -1 : original.lastIndexOf('.');
        if (dot < 0) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "图片缺少扩展名");
        }
        String ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!properties.getAllowedExt().contains(ext)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "只支持 jpg/jpeg/png/webp/gif");
        }

        // 校验文件头魔数，避免伪造 Content-Type / 扩展名上传非图片内容
        String expectedType = "jpeg".equals(ext) ? "jpg" : ext;
        String detectedType = detectImageType(readHeader(file));
        if (detectedType == null || !detectedType.equals(expectedType)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "图片文件内容与格式不匹配，请上传真实图片");
        }

        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        Path base = Paths.get(properties.getDir()).toAbsolutePath().normalize();
        Path target = base.resolve(scene).resolve(date).resolve(filename).normalize();
        if (!target.startsWith(base)) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "非法的文件路径");
        }

        try {
            Files.createDirectories(target.getParent());
            file.transferTo(target.toFile());
        } catch (Exception e) {
            log.error("保存图片失败: {}", target, e);
            throw new BaseException(ErrorCode.PARAM_ERROR, "图片保存失败");
        }

        return properties.getUrlPrefix() + "/" + scene + "/" + date + "/" + filename;
    }

    /**
     * 读取文件头 12 字节用于魔数校验
     *
     * @param file 上传文件
     * @return 实际读取到的文件头字节
     */
    private byte[] readHeader(MultipartFile file) {
        byte[] header = new byte[12];
        int read = 0;
        try (InputStream in = file.getInputStream()) {
            while (read < header.length) {
                int n = in.read(header, read, header.length - read);
                if (n < 0) {
                    break;
                }
                read += n;
            }
        } catch (IOException e) {
            throw new BaseException(ErrorCode.PARAM_ERROR, "读取图片文件失败");
        }
        return read == header.length ? header : Arrays.copyOf(header, read);
    }

    /**
     * 根据文件头魔数识别图片类型
     *
     * @param header 文件头字节
     * @return jpg / png / gif / webp，无法识别返回 null
     */
    private String detectImageType(byte[] header) {
        if (header.length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 'P' && header[2] == 'N' && header[3] == 'G'
                && header[4] == 0x0D && header[5] == 0x0A
                && header[6] == 0x1A && header[7] == 0x0A) {
            return "png";
        }
        if (header.length >= 6
                && header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                && header[3] == '8'
                && (header[4] == '7' || header[4] == '9')
                && header[5] == 'a') {
            return "gif";
        }
        if (header.length >= 12
                && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return "webp";
        }
        return null;
    }

    /**
     * 删除图片文件，当前为空实现（暂不清理本地文件）
     *
     * @param url 图片访问 URL
     */
    @Override
    public void delete(String url) {
        // 可选实现：校验 url 以 urlPrefix 开头，解析相对路径后删除
    }
}