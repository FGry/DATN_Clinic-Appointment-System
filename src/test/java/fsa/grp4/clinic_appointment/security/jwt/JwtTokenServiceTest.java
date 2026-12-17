package fsa.grp4.clinic_appointment.security.jwt;

import fsa.grp4.clinic_appointment.entity.AuthProvider;
import fsa.grp4.clinic_appointment.entity.RefreshToken;
import fsa.grp4.clinic_appointment.entity.Role;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.repository.contract.IUserRepository;
import fsa.grp4.clinic_appointment.security.dto.LoginRequest;
import fsa.grp4.clinic_appointment.security.dto.LoginResponse;
import fsa.grp4.clinic_appointment.security.google.GoogleTokenVerifier;
import fsa.grp4.clinic_appointment.security.service.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtTokenServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private IUserRepository userRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private GoogleTokenVerifier googleTokenVerifier;

    private JwtTokenManager jwtTokenManager;
    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecretKey("404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970");
        jwtProperties.setIssuer("tuda24");
        jwtProperties.setAccessTokenExpiration(86400000L);

        jwtTokenManager = new JwtTokenManager(jwtProperties);
        jwtTokenService = new JwtTokenService(
                jwtTokenManager,
                authenticationManager,
                userRepository,
                refreshTokenService,
                googleTokenVerifier
        );
    }

    @ParameterizedTest(name = "TC03: Đăng nhập vai trò {0} -> cấp JWT chứa quyền {2}")
    @CsvSource({
            "PATIENT, patient.an@gmail.com, ROLE_PATIENT, 1",
            "RECEPTIONIST, receptionist@clinic.vn, ROLE_RECEPTIONIST, 2",
            "DOCTOR, doctor@clinic.vn, ROLE_DOCTOR, 3",
            "ADMIN, admin@clinic.vn, ROLE_ADMIN, 4"
    })
    @DisplayName("TC03: Đăng nhập thành công và cấp JWT hợp lệ theo từng vai trò (Patient, Receptionist, Doctor, Admin)")
    void tc03_loginSuccessForAllRoles_shouldIssueValidJwtWithMatchingRole(
            Role role,
            String username,
            String expectedRoleClaim,
            int userId
    ) {
        User user = User.builder()
                .id(userId)
                .fullName("Test " + role.name())
                .username(username)
                .email(username)
                .password("$2a$10$encodedPassword")
                .authProvider(AuthProvider.LOCAL)
                .role(role)
                .build();
        user.setIsActive(true);

        RefreshToken refreshToken = RefreshToken.builder()
                .id(100 + userId)
                .rawToken("raw-refresh-token-" + role.name())
                .tokenHash("hashed-token")
                .expiryDate(LocalDateTime.now().plusDays(7))
                .user(user)
                .build();

        LoginRequest request = LoginRequest.builder()
                .username(username)
                .password("Valid@123")
                .build();

        when(userRepository.getByUsername(username)).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(mock(Authentication.class));
        when(refreshTokenService.create(user)).thenReturn(refreshToken);

        LoginResponse response = jwtTokenService.login(request);

        assertNotNull(response);
        assertEquals(username, response.getUsername());
        assertEquals(userId, response.getUserId());
        assertEquals("raw-refresh-token-" + role.name(), response.getRefreshToken());

        // Xác thực JWT token thực tế được sinh ra
        String accessToken = response.getAccessToken();
        assertNotNull(accessToken);
        assertTrue(jwtTokenManager.validateToken(accessToken));
        assertEquals(username, jwtTokenManager.getUsernameFromToken(accessToken));
        assertEquals(List.of(expectedRoleClaim), jwtTokenManager.getRolesFromToken(accessToken));
    }

    @Test
    @DisplayName("TC03 (Negative): Đăng nhập sai mật khẩu bị từ chối")
    void loginWithWrongPassword_shouldThrowException() {
        User user = User.builder()
                .id(1)
                .username("an.nv@gmail.com")
                .authProvider(AuthProvider.LOCAL)
                .role(Role.PATIENT)
                .build();
        user.setIsActive(true);

        LoginRequest request = LoginRequest.builder()
                .username("an.nv@gmail.com")
                .password("WrongPass")
                .build();

        when(userRepository.getByUsername("an.nv@gmail.com")).thenReturn(Optional.of(user));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> jwtTokenService.login(request));
        assertEquals("Wrong username or password!", ex.getMessage());
        verify(refreshTokenService, never()).create(any());
    }
}

