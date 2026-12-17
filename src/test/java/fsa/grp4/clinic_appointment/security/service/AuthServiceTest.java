package fsa.grp4.clinic_appointment.security.service;

import fsa.grp4.clinic_appointment.entity.OtpToken;
import fsa.grp4.clinic_appointment.entity.Role;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.repository.implementation.OtpTokenRepositoryImpl;
import fsa.grp4.clinic_appointment.repository.implementation.RefreshTokenRepositoryImpl;
import fsa.grp4.clinic_appointment.repository.implementation.UserRepositoryImpl;
import fsa.grp4.clinic_appointment.security.dto.ResetPasswordRequest;
import fsa.grp4.clinic_appointment.security.dto.VerifyOtpRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepositoryImpl userRepository;

    @Mock
    private OtpTokenRepositoryImpl otpTokenRepository;

    @Mock
    private EmailService emailService;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Mock
    private RefreshTokenRepositoryImpl refreshTokenRepository;

    @InjectMocks
    private AuthService authService;

    private User existingUser;

    @BeforeEach
    void setUp() {
        existingUser = User.builder()
                .id(1)
                .fullName("Nguyễn Văn A")
                .username("an.nv")
                .email("an.nv@gmail.com")
                .password(passwordEncoder.encode("An@123456"))
                .role(Role.PATIENT)
                .build();
        existingUser.setIsActive(true);
    }

    @Test
    @DisplayName("TC04: Khôi phục mật khẩu qua mã OTP 6 chữ số và đăng nhập bằng mật khẩu mới")
    void tc04_forgotPasswordVerifyOtpAndResetPassword_shouldUpdateEncodedPassword() {
        String email = "an.nv@gmail.com";

        // Bước 1: Yêu cầu gửi OTP
        when(userRepository.getByEmail(email)).thenReturn(Optional.of(existingUser));

        String sendOtpMessage = authService.generateAndSendOtp(email);
        assertEquals("Mã OTP đã được gửi đến email của bạn.", sendOtpMessage);

        ArgumentCaptor<OtpToken> otpCaptor = ArgumentCaptor.forClass(OtpToken.class);
        verify(otpTokenRepository).deleteByEmail(email);
        verify(otpTokenRepository).add(otpCaptor.capture());

        OtpToken savedOtpToken = otpCaptor.getValue();
        assertEquals(email, savedOtpToken.getEmail());
        assertNotNull(savedOtpToken.getOtp());
        assertTrue(savedOtpToken.getOtp().matches("\\d{6}"), "OTP phải gồm đúng 6 chữ số");
        assertFalse(savedOtpToken.isVerified());
        assertFalse(savedOtpToken.isExpired());
        verify(emailService).sendOtpEmail(email, savedOtpToken.getOtp());

        // Bước 2: Xác thực đúng 6 số OTP
        VerifyOtpRequest verifyRequest = new VerifyOtpRequest();
        verifyRequest.setEmail(email);
        verifyRequest.setOtp(savedOtpToken.getOtp());

        when(otpTokenRepository.getByEmail(email)).thenReturn(Optional.of(savedOtpToken));

        String verifyMessage = authService.verifyOtp(verifyRequest);
        assertEquals("Xác thực OTP thành công. Bạn có thể đặt lại mật khẩu ngay bây giờ!", verifyMessage);
        assertTrue(savedOtpToken.isVerified());

        // Bước 3: Đặt lại mật khẩu mới (NewAn@123)
        ResetPasswordRequest resetRequest = new ResetPasswordRequest();
        resetRequest.setEmail(email);
        resetRequest.setNewPassword("NewAn@123");

        String resetMessage = authService.resetPassword(resetRequest);
        assertEquals("Mật khẩu đã được đặt lại thành công!", resetMessage);

        verify(userRepository).update(existingUser);
        verify(otpTokenRepository).delete(savedOtpToken);

        // Kiểm tra mật khẩu đã được mã hóa BCrypt và khớp với mật khẩu mới
        assertTrue(passwordEncoder.matches("NewAn@123", existingUser.getPassword()));
        assertFalse(passwordEncoder.matches("An@123456", existingUser.getPassword()));
    }

    @Test
    @DisplayName("TC04 (Negative): Xác thực sai mã OTP bị từ chối")
    void verifyOtp_withWrongCode_shouldThrowException() {
        OtpToken otpToken = new OtpToken(1L, "an.nv@gmail.com", "123456", LocalDateTime.now().plusMinutes(5), false);
        when(otpTokenRepository.getByEmail("an.nv@gmail.com")).thenReturn(Optional.of(otpToken));

        VerifyOtpRequest verifyRequest = new VerifyOtpRequest();
        verifyRequest.setEmail("an.nv@gmail.com");
        verifyRequest.setOtp("654321");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authService.verifyOtp(verifyRequest));
        assertEquals("Mã OTP không chính xác", ex.getMessage());
        assertFalse(otpToken.isVerified());
    }

    @Test
    @DisplayName("TC04 (Negative): Đặt lại mật khẩu khi OTP chưa xác thực bị chặn")
    void resetPassword_whenOtpNotVerified_shouldThrowException() {
        OtpToken otpToken = new OtpToken(1L, "an.nv@gmail.com", "123456", LocalDateTime.now().plusMinutes(5), false);
        when(otpTokenRepository.getByEmail("an.nv@gmail.com")).thenReturn(Optional.of(otpToken));

        ResetPasswordRequest resetRequest = new ResetPasswordRequest();
        resetRequest.setEmail("an.nv@gmail.com");
        resetRequest.setNewPassword("NewAn@123");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authService.resetPassword(resetRequest));
        assertEquals("Mã OTP chưa được xác thực. Vui lòng xác thực mã OTP trước khi đặt lại mật khẩu.", ex.getMessage());
        verify(userRepository, never()).update(any());
    }
}

