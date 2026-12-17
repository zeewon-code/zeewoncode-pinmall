package com.zeewoncode.pinmall.buyer.controller;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.zeewoncode.pinmall.buyer.service.UserService;
import com.zeewoncode.pinmall.buyer.service.VerificationCodeService;
import com.zeewoncode.pinmall.dto.ChangePasswordDTO;
import com.zeewoncode.pinmall.dto.LoginDTO;
import com.zeewoncode.pinmall.dto.RegisterDTO;
import com.zeewoncode.pinmall.dto.ResetPasswordDTO;
import com.zeewoncode.pinmall.security.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class UserControllerLoggingTest {

    @Mock
    private UserService userService;
    @Mock
    private VerificationCodeService verificationCodeService;

    @InjectMocks
    private UserController controller;

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(UserController.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
    }

    @Test
    void authLogsDoNotContainCredentialsOrRawPhone() {
        String phone = "13900000001";
        String password = "SecretPass123";
        String code = "654321";
        String newPassword = "NewSecret456";
        String resetToken = "reset-token-secret-xyz";

        controller.register(RegisterDTO.builder()
                .phone(phone).password(password).nickname("tester").code(code).build());
        controller.getRegisterCode(phone);
        controller.login(LoginDTO.builder().phone(phone).password(password).build());
        controller.changePassword(ChangePasswordDTO.builder()
                .oldPassword(password).newPassword(newPassword).build(), new LoginUser(3L, 1));
        controller.getResetCode(phone);
        controller.resetPassword(ResetPasswordDTO.builder()
                .resetToken(resetToken).newPassword(newPassword).build());

        String logs = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .collect(Collectors.joining("\n"));

        assertThat(logs)
                .doesNotContain(password)
                .doesNotContain(code)
                .doesNotContain(newPassword)
                .doesNotContain(resetToken)
                .doesNotContain(phone);
        assertThat(logs).contains("139****0001");
        assertThat(logs).contains("userId=3");
    }
}
