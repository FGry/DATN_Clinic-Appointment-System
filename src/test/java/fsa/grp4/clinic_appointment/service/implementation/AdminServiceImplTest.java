package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dao.contract.ISpecialtyDAO;
import fsa.grp4.clinic_appointment.dao.contract.IUserDAO;
import fsa.grp4.clinic_appointment.entity.Specialty;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.exception.NotFoundException;
import fsa.grp4.clinic_appointment.mapper.AdminDoctorMapper;
import fsa.grp4.clinic_appointment.mapper.IPatientMapper;
import fsa.grp4.clinic_appointment.mapper.IReceptionistMapper;
import fsa.grp4.clinic_appointment.mapper.SpecialtyMapper;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.IUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private ISpecialtyDAO specialtyDAO;
    @Mock
    private SpecialtyMapper specialtyMapper;
    @Mock
    private IUserDAO userDAO;
    @Mock
    private IReceptionistMapper receptionistMapper;
    @Mock
    private IPatientMapper patientMapper;
    @Mock
    private BCryptPasswordEncoder bCryptPasswordEncoder;
    @Mock
    private AdminDoctorMapper adminDoctorMapper;
    @Mock
    private IUserRepository userRepository;
    @Mock
    private IDoctorRepository doctorRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminServiceImpl adminService;

    @BeforeEach
    void setUp() {
        adminService = new AdminServiceImpl(
                specialtyDAO,
                specialtyMapper,
                userDAO,
                receptionistMapper,
                patientMapper,
                bCryptPasswordEncoder,
                adminDoctorMapper,
                userRepository,
                doctorRepository,
                passwordEncoder
        );
    }

    @Test
    void deleteSpecialty_shouldThrowConflict_whenDoctorsExistInSpecialty() {
        Specialty specialty = Specialty.builder().id(1).name("Nội tổng quát").build();
        when(specialtyDAO.findById(1)).thenReturn(Optional.of(specialty));
        when(doctorRepository.existsBySpecialtyId(1)).thenReturn(true);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> adminService.deleteSpecialty(1)
        );

        assertEquals("Hiện chuyên khoa vẫn đang có bác sĩ phụ trách", exception.getMessage());
        verify(specialtyDAO, never()).deleteById(1);
    }

    @Test
    void deleteSpecialty_shouldDelete_whenNoDoctorsInSpecialty() {
        Specialty specialty = Specialty.builder().id(2).name("Nhi khoa").build();
        when(specialtyDAO.findById(2)).thenReturn(Optional.of(specialty));
        when(doctorRepository.existsBySpecialtyId(2)).thenReturn(false);

        adminService.deleteSpecialty(2);

        verify(specialtyDAO).deleteById(2);
    }

    @Test
    void deleteSpecialty_shouldThrowNotFound_whenSpecialtyMissing() {
        when(specialtyDAO.findById(99)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> adminService.deleteSpecialty(99));
        verify(doctorRepository, never()).existsBySpecialtyId(99);
        verify(specialtyDAO, never()).deleteById(99);
    }
}

