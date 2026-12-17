package fsa.grp4.clinic_appointment.security.service;

import fsa.grp4.clinic_appointment.dao.contract.IUserDAO;
import fsa.grp4.clinic_appointment.entity.AuthProvider;
import fsa.grp4.clinic_appointment.entity.Role;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.security.dto.RegistrationRequest;
import fsa.grp4.clinic_appointment.security.dto.RegistrationResponse;
import fsa.grp4.clinic_appointment.security.jwt.JwtTokenManager;
import fsa.grp4.clinic_appointment.security.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private JwtTokenManager jwtTokenManager;

    @Mock
    private UserMapper userMapper;

    @Mock
    private IUserDAO userDAO;

    private BCryptPasswordEncoder bCryptPasswordEncoder;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        bCryptPasswordEncoder = new BCryptPasswordEncoder();
        userService = new UserServiceImpl(jwtTokenManager, bCryptPasswordEncoder, userMapper, userDAO);
    }

    private RegistrationRequest createValidPatientRequest() {
        return RegistrationRequest.builder()
                .firstName("Nguyễn Văn")
                .lastName("A")
                .username("an.nv")
                .password("An@123456")
                .passwordConfirmation("An@123456")
                .phone("0987654321")
                .email("an.nv@gmail.com")
                .address("Hà Nội")
                .dob(LocalDate.of(1998, 5, 10))
                .gender(true)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("TC01: Đăng ký tài khoản bệnh nhân hợp lệ - băm BCrypt và gán role PATIENT")
    void tc01_registerValidPatient_shouldHashPasswordWithBCryptAndCreatePatientRole() {
        RegistrationRequest request = createValidPatientRequest();

        when(userDAO.existsByPhoneNumber("0987654321")).thenReturn(Optional.empty());
        when(userDAO.getByEmail("an.nv@gmail.com")).thenReturn(Optional.empty());
        when(userDAO.add(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegistrationResponse response = userService.registration(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userDAO).add(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        assertEquals("Nguyễn Văn A", savedUser.getFullName());
        assertEquals("an.nv", savedUser.getUsername());
        assertEquals("0987654321", savedUser.getPhone());
        assertEquals("an.nv@gmail.com", savedUser.getEmail());
        assertEquals(Role.PATIENT, savedUser.getRole());
        assertEquals(AuthProvider.LOCAL, savedUser.getAuthProvider());
        assertTrue(savedUser.getIsActive());

        // Kiểm tra mật khẩu đã được mã hóa bằng BCrypt và khớp với mật khẩu gốc
        assertNotEquals("An@123456", savedUser.getPassword());
        assertTrue(savedUser.getPassword().startsWith("$2"));
        assertTrue(bCryptPasswordEncoder.matches("An@123456", savedUser.getPassword()));

        assertNotNull(response);
        assertTrue(response.getMessage().contains("Đăng ký thành công"));
    }

    @Test
    @DisplayName("TC02: Đăng ký thất bại do trùng Email đã tồn tại trong hệ thống")
    void tc02_registerDuplicateEmail_shouldThrowConflictAndNotSaveUser() {
        RegistrationRequest request = createValidPatientRequest();
        User existingUser = User.builder()
                .id(1)
                .email("an.nv@gmail.com")
                .phone("0911111111")
                .role(Role.PATIENT)
                .build();

        when(userDAO.existsByPhoneNumber("0987654321")).thenReturn(Optional.empty());
        when(userDAO.getByEmail("an.nv@gmail.com")).thenReturn(Optional.of(existingUser));

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> userService.registration(request)
        );

        assertEquals("Email đã tồn tại", exception.getMessage());
        verify(userDAO, never()).add(any(User.class));
    }

    @Test
    @DisplayName("TC02: Đăng ký thất bại do trùng SĐT đã tồn tại trong hệ thống")
    void tc02_registerDuplicatePhone_shouldThrowConflictAndNotSaveUser() {
        RegistrationRequest request = createValidPatientRequest();
        User existingUser = User.builder()
                .id(1)
                .email("other@gmail.com")
                .phone("0987654321")
                .role(Role.PATIENT)
                .build();

        when(userDAO.existsByPhoneNumber("0987654321")).thenReturn(Optional.of(existingUser));

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> userService.registration(request)
        );

        assertEquals("Số điện thoại đã tồn tại", exception.getMessage());
        verify(userDAO, never()).add(any(User.class));
    }
}

