package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dto.appointment.AppointmentResponse;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentStatusRequest;
import fsa.grp4.clinic_appointment.dto.doctor.DoctorScheduleRequest;
import fsa.grp4.clinic_appointment.dto.doctor.DoctorScheduleResponse;
import fsa.grp4.clinic_appointment.entity.*;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.mapper.AdminDoctorMapper;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.IUserRepository;
import fsa.grp4.clinic_appointment.security.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceptionistServiceImplTest {

    @Mock
    private IDoctorRepository doctorRepository;

    @Mock
    private IAppointmentRepository appointmentRepository;

    @Mock
    private IUserRepository userRepository;

    @Mock
    private AdminDoctorMapper adminDoctorMapper;

    @Mock
    private EmailService emailService;

    private ReceptionistServiceImpl receptionistService;

    private Doctor drLeLan;
    private User patientUser;
    private Specialty noiKhoa;

    @BeforeEach
    void setUp() {
        receptionistService = new ReceptionistServiceImpl(
                doctorRepository,
                appointmentRepository,
                userRepository,
                adminDoctorMapper,
                emailService
        );

        noiKhoa = Specialty.builder()
                .id(1)
                .name("Nội khoa")
                .description("Khám nội")
                .build();

        User doctorUser = User.builder()
                .id(30)
                .fullName("BS. Lê Lan")
                .username("lelan")
                .email("lelan@clinic.vn")
                .role(Role.DOCTOR)
                .build();
        doctorUser.setIsActive(true);

        drLeLan = Doctor.builder()
                .id(7)
                .user(doctorUser)
                .specialty(noiKhoa)
                .fee(new BigDecimal("220000"))
                .experience("8 năm")
                .schedules(new ArrayList<>())
                .build();

        patientUser = User.builder()
                .id(10)
                .fullName("Nguyễn Văn A")
                .username("an.nv")
                .email("an.nv@gmail.com")
                .phone("0987654321")
                .role(Role.PATIENT)
                .build();
    }

    @Test
    @DisplayName("TC06: Lễ tân thiết lập ca trực bác sĩ BS. Lê Lan ngày 12/12/2026 (08:00 - 17:30)")
    void tc06_createSchedule_shouldCreateActiveScheduleForDoctor() {
        LocalDate scheduleDate = LocalDate.of(2026, 12, 12);
        LocalTime startTime = LocalTime.of(8, 0);
        LocalTime endTime = LocalTime.of(17, 30);

        DoctorScheduleRequest request = DoctorScheduleRequest.builder()
                .doctorId(7)
                .date(scheduleDate)
                .startTime(startTime)
                .endTime(endTime)
                .build();

        when(doctorRepository.findById(7)).thenReturn(Optional.of(drLeLan));
        when(doctorRepository.findScheduleByDoctorIdAndDate(7, scheduleDate)).thenReturn(Optional.empty());
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(invocation -> {
            Doctor doc = invocation.getArgument(0);
            doc.getSchedules().forEach(s -> {
                if (s.getId() == 0) {
                    s.setId(501);
                }
            });
            return doc;
        });

        DoctorScheduleResponse response = receptionistService.createSchedule(request);

        verify(doctorRepository).save(drLeLan);
        assertEquals(1, drLeLan.getSchedules().size());

        DoctorSchedule savedSchedule = drLeLan.getSchedules().get(0);
        assertTrue(savedSchedule.getIsActive());
        assertEquals(scheduleDate, savedSchedule.getDate());
        assertEquals(startTime, savedSchedule.getStartTime());
        assertEquals(endTime, savedSchedule.getEndTime());

        assertNotNull(response);
        assertEquals(501, response.getId());
        assertEquals(7, response.getDoctorId());
        assertEquals("BS. Lê Lan", response.getDoctorName());
        assertEquals(scheduleDate, response.getDate());
        assertEquals(startTime, response.getStartTime());
        assertEquals(endTime, response.getEndTime());
    }

    @Test
    @DisplayName("TC06 (Negative): Không cho phép tạo trùng ca trực cho cùng bác sĩ trong cùng ngày")
    void tc06_createSchedule_whenDateAlreadyExists_shouldThrowConflict() {
        LocalDate scheduleDate = LocalDate.of(2026, 12, 12);
        DoctorSchedule existing = DoctorSchedule.builder()
                .id(501)
                .doctor(drLeLan)
                .date(scheduleDate)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(17, 30))
                .build();

        DoctorScheduleRequest request = DoctorScheduleRequest.builder()
                .doctorId(7)
                .date(scheduleDate)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(17, 30))
                .build();

        when(doctorRepository.findById(7)).thenReturn(Optional.of(drLeLan));
        when(doctorRepository.findScheduleByDoctorIdAndDate(7, scheduleDate)).thenReturn(Optional.of(existing));

        ConflictException ex = assertThrows(
                ConflictException.class,
                () -> receptionistService.createSchedule(request)
        );

        assertEquals("Lịch làm việc cho ngày này đã tồn tại", ex.getMessage());
        verify(doctorRepository, never()).save(any());
    }

    @Test
    @DisplayName("TC07: Lễ tân duyệt xác nhận lịch hẹn PENDING -> CONFIRMED và gửi email thông báo")
    void tc07_updateAppointmentStatus_fromPendingToConfirmed_shouldUpdateAndSendEmail() {
        Appointment pendingAppointment = Appointment.builder()
                .id(301)
                .patient(patientUser)
                .doctor(drLeLan)
                .appointmentDate(LocalDate.of(2026, 12, 12))
                .appointmentTime(LocalTime.of(9, 0))
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.PENDING)
                .build();

        when(appointmentRepository.findByStatus(AppointmentStatus.PENDING))
                .thenReturn(List.of(pendingAppointment));
        when(appointmentRepository.findById(301)).thenReturn(Optional.of(pendingAppointment));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // 1. Lấy danh sách yêu cầu chờ duyệt
        List<AppointmentResponse> pendingList = receptionistService.getAppointments(null);
        assertEquals(1, pendingList.size());
        assertEquals(AppointmentStatus.PENDING, pendingList.get(0).getStatus());

        // 2. Lễ tân nhấn Xác nhận (CONFIRMED)
        AppointmentStatusRequest statusRequest = AppointmentStatusRequest.builder()
                .status(AppointmentStatus.CONFIRMED)
                .build();

        AppointmentResponse confirmedResponse = receptionistService.updateAppointmentStatus(301, statusRequest);

        assertEquals(301, confirmedResponse.getId());
        assertEquals(AppointmentStatus.CONFIRMED, confirmedResponse.getStatus());
        assertEquals(AppointmentStatus.CONFIRMED, pendingAppointment.getStatus());

        verify(appointmentRepository).save(pendingAppointment);
        verify(emailService).sendAppointmentConfirmedEmail(pendingAppointment);
    }
}

