package fsa.grp4.clinic_appointment.security.service;

import fsa.grp4.clinic_appointment.dao.contract.IUserDAO;
import fsa.grp4.clinic_appointment.dto.user.UserResponse;
import fsa.grp4.clinic_appointment.entity.AuthProvider;
import fsa.grp4.clinic_appointment.entity.Role;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.security.dto.AuthenticatedUserDto;
import fsa.grp4.clinic_appointment.security.dto.RegistrationRequest;
import fsa.grp4.clinic_appointment.security.dto.RegistrationResponse;
import fsa.grp4.clinic_appointment.security.jwt.JwtTokenManager;
import fsa.grp4.clinic_appointment.security.mapper.UserMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class UserServiceImpl implements IUserService {
    private final JwtTokenManager jwtTokenManager;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final UserMapper userMapper;
    private final IUserDAO userDAO;

    public UserServiceImpl(JwtTokenManager jwtTokenManager, BCryptPasswordEncoder bCryptPasswordEncoder, UserMapper userMapper, IUserDAO userDAO) {
        this.jwtTokenManager = jwtTokenManager;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.userMapper = userMapper;
        this.userDAO = userDAO;
    }

    @Override
    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        Optional<User> user = userDAO.findByUserName(username);
        return user.orElse(null);
    }

    @Override
    public List<UserResponse> getAllUser() {
        return userMapper.toUserResponses(userDAO.getAll());
    }


    @Override
    @Transactional
    public RegistrationResponse registration(RegistrationRequest registrationRequest) {
        Optional<User> u = userDAO.existsByPhoneNumber(registrationRequest.getPhone());
        if (u.isPresent()) {
            throw new ConflictException("Số điện thoại đã tồn tại");
        }

        Optional<User> u1 = userDAO.getByEmail(registrationRequest.getEmail());
        if (registrationRequest.getEmail() != null && u1.isPresent()) {
            throw new ConflictException("Email đã tồn tại");
        }

        User user = User.builder()
                .fullName(buildFullName(registrationRequest))
                .username(registrationRequest.getUsername())
                .password(bCryptPasswordEncoder.encode(registrationRequest.getPassword()))
                .authProvider(AuthProvider.LOCAL)
                .phone(registrationRequest.getPhone())
                .email(registrationRequest.getEmail())
                .address(defaultString(registrationRequest.getAddress()))
                .gender(registrationRequest.isGender())
                .role(Role.PATIENT)
                .build();
        user.setIsActive(true);
        userDAO.add(user);

        return new RegistrationResponse("Đăng ký thành công! " + user.getUsername());
    }

    private String buildFullName(RegistrationRequest registrationRequest) {
        return (defaultString(registrationRequest.getFirstName()) + " " +
                defaultString(registrationRequest.getLastName())).trim();
    }

    private String defaultString(String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    public AuthenticatedUserDto findAuthenticatedUserByUsername(String username) {
        final User user = findByUsername(username);
        return userMapper.convertToAuthenticatedUserDto(user);
    }


}
