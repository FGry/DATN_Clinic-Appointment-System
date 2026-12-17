package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dto.appointment.AppointmentRequest;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.mapper.AdminDoctorMapper;
import fsa.grp4.clinic_appointment.mapper.SpecialtyMapper;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.ISpecialtyRepository;
import fsa.grp4.clinic_appointment.repository.contract.IUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PatientAppointmentServiceImplTest {

    @Mock
    private IAppointmentRepository appointmentRepository;
    @Mock
    private IDoctorRepository doctorRepository;
    @Mock
    private IUserRepository userRepository;
    @Mock
    private ISpecialtyRepository specialtyRepository;
    @Mock
    private AdminDoctorMapper adminDoctorMapper;
    @Mock
    private SpecialtyMapper specialtyMapper;

    private PatientAppointmentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PatientAppointmentServiceImpl(
                appointmentRepository,
                doctorRepository,
                userRepository,
                specialtyRepository,
                adminDoctorMapper,
                specialtyMapper
        );
    }

    @Test
    void shouldRejectPastTimeSlotTodayWhenBooking() {
        LocalDate today = LocalDate.now();
        LocalTime pastTime = LocalTime.now().minusMinutes(30);
        if (pastTime.isAfter(LocalTime.now())) {
            // Quanh 00:00-00:29 -> dùng 00:00 để chắc chắn không ở tương lai
            pastTime = LocalTime.MIN;
        }

        AppointmentRequest request = AppointmentRequest.builder()
                .doctorId(1)
                .appointmentDate(today)
                .appointmentTime(pastTime)
                .build();

        ConflictException exception = assertThrows(ConflictException.class, () -> service.createMyAppointment(request));
        assertEquals("Khung giờ này đã qua. Vui lòng chọn khung giờ khác.", exception.getMessage());
        verifyNoInteractions(appointmentRepository);
    }

    @Test
    void shouldRejectPastDateAndEqualTimeButAllowFutureTime() {
        LocalDate today = LocalDate.of(2026, 12, 17);
        LocalTime now = LocalTime.of(14, 0);

        ConflictException pastDateEx = assertThrows(
                ConflictException.class,
                () -> service.validateNotPastDateTime(today.minusDays(1), LocalTime.of(15, 0), today, now)
        );
        assertEquals("Không thể đặt lịch khám cho ngày trong quá khứ.", pastDateEx.getMessage());

        ConflictException equalTimeEx = assertThrows(
                ConflictException.class,
                () -> service.validateNotPastDateTime(today, LocalTime.of(14, 0), today, now)
        );
        assertEquals("Khung giờ này đã qua. Vui lòng chọn khung giờ khác.", equalTimeEx.getMessage());

        assertDoesNotThrow(() -> service.validateNotPastDateTime(today, LocalTime.of(14, 30), today, now));
        assertDoesNotThrow(() -> service.validateNotPastDateTime(today.plusDays(1), LocalTime.of(8, 0), today, now));
    }
}
