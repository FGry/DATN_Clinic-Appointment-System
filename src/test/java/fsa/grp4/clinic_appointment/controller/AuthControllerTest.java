package fsa.grp4.clinic_appointment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import fsa.grp4.clinic_appointment.entity.Role;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.exception.GlobalExceptionHandler;
import fsa.grp4.clinic_appointment.security.dto.*;
import fsa.grp4.clinic_appointment.security.jwt.JwtProperties;
import fsa.grp4.clinic_appointment.security.jwt.JwtTokenManager;
import fsa.grp4.clinic_appointment.security.jwt.JwtTokenService;
import fsa.grp4.clinic_appointment.security.service.AuthService;
import fsa.grp4.clinic_appointment.security.service.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private UserServiceImpl userService;

    @Mock
    private AuthService authService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private JwtTokenManager jwtTokenManager;

    @BeforeEach
    void setUp() {
        AuthController authController = new AuthController(jwtTokenService, userService);
        ReflectionTestUtils.setField(authController, "authService", authService);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        mockMvc = MockMvcBuilders.standaloneSetup(authController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(
                        new StringHttpMessageConverter(StandardCharsets.UTF_8),
                        new MappingJackson2HttpMessageConverter(objectMapper)
                )
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();

        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecretKey("404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        jwtProperties.setIssuer("tuda24");
        jwtProperties.setAccessTokenExpiration(86400000L);
        jwtTokenManager = new JwtTokenManager(jwtProperties);
    }

    @Test
    @DisplayName("TC01 API: POST /api/auth/register trả về 200 OK khi đăng ký bệnh nhân hợp lệ")
    void tc01_registerEndpoint_shouldReturn200WhenValid() throws Exception {
        RegistrationRequest request = RegistrationRequest.builder()
                .firstName("Nguyễn Văn")
                .lastName("A")
                .username("an.nv")
                .password("An@123456")
                .passwordConfirmation("An@123456")
                .phone("0987654321")
                .email("an.nv@gmail.com")
                .gender(true)
                .active(true)
                .build();

        when(userService.registration(any(RegistrationRequest.class)))
                .thenReturn(new RegistrationResponse("Đăng ký thành công! an.nv"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCode").value(200))
                .andExpect(jsonPath("$.message").value("Đăng ký thành công"))
                .andExpect(jsonPath("$.data.message").value("Đăng ký thành công! an.nv"));
    }

    @Test
    @DisplayName("TC02 API: POST /api/auth/register trả về 409 Conflict khi trùng Email/SĐT")
    void tc02_registerEndpoint_shouldReturn409WhenEmailOrPhoneExists() throws Exception {
        RegistrationRequest request = RegistrationRequest.builder()
                .firstName("Nguyễn Văn")
                .lastName("A")
                .username("an.nv")
                .password("An@123456")
                .phone("0987654321")
                .email("an.nv@gmail.com")
                .build();

        when(userService.registration(any(RegistrationRequest.class)))
                .thenThrow(new ConflictException("Email đã tồn tại"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.statusCode").value(409))
                .andExpect(jsonPath("$.message").value("Email đã tồn tại"));
    }

    @ParameterizedTest(name = "TC03 API: POST /api/auth/login cho vai trò {0}")
    @CsvSource({
            "PATIENT, patient.an@gmail.com, ROLE_PATIENT, 1",
            "RECEPTIONIST, receptionist@clinic.vn, ROLE_RECEPTIONIST, 2",
            "DOCTOR, doctor@clinic.vn, ROLE_DOCTOR, 3",
            "ADMIN, admin@clinic.vn, ROLE_ADMIN, 4"
    })
    @DisplayName("TC03 API: POST /api/auth/login trả về JWT hợp lệ và cookie cho 4 vai trò")
    void tc03_loginEndpoint_shouldReturnValidJwtAndCookiesForAllRoles(
            Role role,
            String username,
            String expectedRoleClaim,
            int userId
    ) throws Exception {
        User user = User.builder().id(userId).username(username).role(role).build();
        String jwt = jwtTokenManager.generateAccessToken(user);

        LoginRequest request = LoginRequest.builder()
                .username(username)
                .password("Valid@123")
                .build();

        when(jwtTokenService.login(any(LoginRequest.class)))
                .thenReturn(new LoginResponse(jwt, "refresh-" + role.name(), username, userId));

        String responseBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Set-Cookie",
                        org.hamcrest.Matchers.hasItem(containsString("accessToken="))))
                .andExpect(header().stringValues("Set-Cookie",
                        org.hamcrest.Matchers.hasItem(containsString("refreshToken="))))
                .andExpect(jsonPath("$.message").value("Đăng nhập thành công"))
                .andExpect(jsonPath("$.data.username").value(username))
                .andExpect(jsonPath("$.data.userId").value(userId))
                .andExpect(jsonPath("$.data.accessToken").value(jwt))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertTrue(jwtTokenManager.validateToken(jwt));
        assertEquals(List.of(expectedRoleClaim), jwtTokenManager.getRolesFromToken(jwt));
        assertTrue(responseBody.contains(jwt));
    }

    @Test
    @DisplayName("TC04 API: Luồng Quên mật khẩu -> Xác thực OTP -> Đặt lại mật khẩu -> Đăng nhập mật khẩu mới")
    void tc04_forgotVerifyResetAndLoginFlow_shouldSucceed() throws Exception {
        String email = "an.nv@gmail.com";

        when(authService.generateAndSendOtp(email))
                .thenReturn("Mã OTP đã được gửi đến email của bạn.");
        when(authService.verifyOtp(any(VerifyOtpRequest.class)))
                .thenReturn("Xác thực OTP thành công. Bạn có thể đặt lại mật khẩu ngay bây giờ!");
        when(authService.resetPassword(any(ResetPasswordRequest.class)))
                .thenReturn("Mật khẩu đã được đặt lại thành công!");

        // 1. Quên mật khẩu - gửi OTP
        ForgotPasswordRequest forgotRequest = new ForgotPasswordRequest();
        forgotRequest.setEmail(email);

        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(forgotRequest)))
                .andExpect(status().isOk())
                .andExpect(content().string("Mã OTP đã được gửi đến email của bạn."));

        // 2. Xác thực 6 số OTP
        VerifyOtpRequest verifyRequest = new VerifyOtpRequest();
        verifyRequest.setEmail(email);
        verifyRequest.setOtp("123456");

        mockMvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(verifyRequest)))
                .andExpect(status().isOk())
                .andExpect(content().string("Xác thực OTP thành công. Bạn có thể đặt lại mật khẩu ngay bây giờ!"));

        // 3. Đặt lại mật khẩu mới NewAn@123
        ResetPasswordRequest resetRequest = new ResetPasswordRequest();
        resetRequest.setEmail(email);
        resetRequest.setNewPassword("NewAn@123");

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resetRequest)))
                .andExpect(status().isOk())
                .andExpect(content().string("Mật khẩu đã được đặt lại thành công!"));

        // 4. Đăng nhập lại bằng mật khẩu mới
        User user = User.builder().id(1).username(email).role(Role.PATIENT).build();
        String newJwt = jwtTokenManager.generateAccessToken(user);
        when(jwtTokenService.login(any(LoginRequest.class)))
                .thenReturn(new LoginResponse(newJwt, "new-refresh-token", email, 1));

        LoginRequest loginRequest = LoginRequest.builder()
                .username(email)
                .password("NewAn@123")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Đăng nhập thành công"))
                .andExpect(jsonPath("$.data.accessToken").value(newJwt));
    }
}
