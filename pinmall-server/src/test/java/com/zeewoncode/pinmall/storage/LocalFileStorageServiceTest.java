package com.zeewoncode.pinmall.storage;

import com.zeewoncode.pinmall.config.UploadProperties;
import com.zeewoncode.pinmall.constant.ErrorCode;
import com.zeewoncode.pinmall.exception.BaseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class LocalFileStorageServiceTest {

    @TempDir
    Path tempDir;

    private LocalFileStorageService service;

    @BeforeEach
    void setUp() {
        UploadProperties properties = new UploadProperties();
        properties.setDir(tempDir.toString());
        properties.setUrlPrefix("/uploads");
        properties.setMaxSize(5 * 1024 * 1024);
        properties.setAllowedExt(List.of("jpg", "jpeg", "png", "webp", "gif"));
        service = new LocalFileStorageService(properties);
    }

    @Test
    void acceptsSupportedImageMagicBytes() throws Exception {
        List<Case> cases = List.of(
                new Case("a.jpg", "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF,
                        0, 0, 0, 0, 0, 0, 0, 0, 0}, ".jpg"),
                new Case("b.jpeg", "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF,
                        0, 0, 0, 0, 0, 0, 0, 0, 0}, ".jpeg"),
                new Case("c.png", "image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G',
                        0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0}, ".png"),
                new Case("d.gif", "image/gif", new byte[]{'G', 'I', 'F', '8', '9', 'a',
                        0, 0, 0, 0, 0, 0}, ".gif"),
                new Case("e.webp", "image/webp", new byte[]{'R', 'I', 'F', 'F',
                        0, 0, 0, 0, 'W', 'E', 'B', 'P'}, ".webp"));

        for (Case item : cases) {
            MockMultipartFile file = new MockMultipartFile("file", item.name,
                    item.contentType, item.bytes);

            String url = service.upload(file, "product");

            assertThat(url).startsWith("/uploads/product/").endsWith(item.urlSuffix);
            String relative = url.substring("/uploads/".length());
            assertThat(Files.exists(tempDir.resolve(relative))).isTrue();
            assertThat(Files.size(tempDir.resolve(relative))).isEqualTo(item.bytes.length);
        }
    }

    @Test
    void rejectsFakeImageWithTextContent() {
        MockMultipartFile file = new MockMultipartFile("file", "fake.png", "image/png",
                "not an image".getBytes(StandardCharsets.UTF_8));

        BaseException ex = catchThrowableOfType(
                () -> service.upload(file, "product"), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.PARAM_ERROR.getCode());
        assertThat(ex.getMessage()).contains("图片文件内容与格式不匹配");
    }

    @Test
    void rejectsMismatchedMagicBytesAndExtension() {
        byte[] pngHeader = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A,
                0, 0, 0, 0};
        MockMultipartFile file = new MockMultipartFile("file", "fake.jpg", "image/jpeg",
                pngHeader);

        BaseException ex = catchThrowableOfType(
                () -> service.upload(file, "product"), BaseException.class);

        assertThat(ex.getCode()).isEqualTo(ErrorCode.PARAM_ERROR.getCode());
        assertThat(ex.getMessage()).contains("图片文件内容与格式不匹配");
    }

    private record Case(String name, String contentType, byte[] bytes, String urlSuffix) {
    }
}
