package fsa.grp4.clinic_appointment.service.implementation;

import com.fasterxml.jackson.databind.ObjectMapper;
import fsa.grp4.clinic_appointment.dto.ai.ChatMessage;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageRequest;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageResponse;
import fsa.grp4.clinic_appointment.dto.ai.DoctorCardDto;
import fsa.grp4.clinic_appointment.entity.*;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.ISpecialtyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiTriageServiceImplTest {

    @Mock
    private ISpecialtyRepository specialtyRepository;

    @Mock
    private IDoctorRepository doctorRepository;

    @Mock
    private IAppointmentRepository appointmentRepository;

    private AiTriageServiceImpl aiTriageService;

    private Specialty noiTongQuat;
    private Specialty nhiKhoa;
    private Doctor bsAn;
    private Doctor bsBinh;
    private LocalDate tomorrow;

    @BeforeEach
    void setUp() {
        aiTriageService = new AiTriageServiceImpl(
                specialtyRepository,
                doctorRepository,
                appointmentRepository,
                new ObjectMapper()
        );

        noiTongQuat = Specialty.builder().id(1).name("Nội tổng quát").description("Khám nội").build();
        nhiKhoa = Specialty.builder().id(2).name("Nhi khoa").description("Khám nhi").build();

        User userAn = User.builder().id(10).fullName("Nguyễn Văn An").email("an@clinic.vn").username("an").build();
        userAn.setIsActive(true);
        bsAn = Doctor.builder()
                .id(100)
                .user(userAn)
                .specialty(noiTongQuat)
                .fee(new BigDecimal("200000"))
                .experience("10 năm")
                .build();
        // Cố tình để isActive = null giống AdminServiceImpl.createDoctor
        bsAn.setIsActive(null);

        User userBinh = User.builder().id(11).fullName("Trần Thị Bình").email("binh@clinic.vn").username("binh").build();
        userBinh.setIsActive(true);
        bsBinh = Doctor.builder()
                .id(101)
                .user(userBinh)
                .specialty(nhiKhoa)
                .fee(new BigDecimal("250000"))
                .experience("8 năm")
                .build();
        bsBinh.setIsActive(true);

        tomorrow = LocalDate.now().plusDays(1);
    }

    @Test
    void shouldSuggestSpecialtyAndDoctorNearestScheduleWithAvailableSlots() {
        DoctorSchedule schedule = DoctorSchedule.builder()
                .id(1)
                .doctor(bsAn)
                .date(tomorrow)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(10, 0))
                .build();
        schedule.setIsActive(true);

        Appointment booked = Appointment.builder()
                .id(50)
                .doctor(bsAn)
                .appointmentDate(tomorrow)
                .appointmentTime(LocalTime.of(8, 30))
                .status(AppointmentStatus.CONFIRMED)
                .build();

        Appointment cancelled = Appointment.builder()
                .id(51)
                .doctor(bsAn)
                .appointmentDate(tomorrow)
                .appointmentTime(LocalTime.of(9, 0))
                .status(AppointmentStatus.CANCELLED)
                .build();

        when(specialtyRepository.getAll()).thenReturn(List.of(noiTongQuat, nhiKhoa));
        when(doctorRepository.findAll()).thenReturn(List.of(bsAn, bsBinh));
        when(doctorRepository.findSchedulesByDoctorId(100)).thenReturn(List.of(schedule));
        when(appointmentRepository.findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(100, tomorrow))
                .thenReturn(List.of(booked, cancelled));

        ChatTriageRequest request = new ChatTriageRequest();
        request.setUserMessage("Tôi bị đau đầu và chóng mặt");

        ChatTriageResponse response = aiTriageService.triage(request);

        assertNotNull(response.getSpecialty());
        assertEquals("Nội tổng quát", response.getSpecialty().getName());
        assertEquals(1, response.getSuggestedDoctors().size());

        DoctorCardDto card = response.getSuggestedDoctors().get(0);
        assertEquals("Nguyễn Văn An", card.getFullName());
        assertEquals(tomorrow, card.getNearestWorkDate());
        assertEquals(LocalTime.of(8, 0), card.getShiftStartTime());
        assertEquals(LocalTime.of(10, 0), card.getShiftEndTime());
        // 08:00, 09:00 (cancelled -> trống), 09:30 (08:30 đã đặt)
        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(9, 0), LocalTime.of(9, 30)),
                card.getAvailableSlots().stream().map(DoctorCardDto.AvailableSlot::getStartTime).toList());
        assertTrue(response.getReplyText().contains("Ngày khám gần nhất"));
    }

    @Test
    void shouldUseConversationHistoryWhenAskingForDoctorSuggestion() {
        DoctorSchedule schedule = DoctorSchedule.builder()
                .id(2)
                .doctor(bsBinh)
                .date(tomorrow)
                .startTime(LocalTime.of(13, 0))
                .endTime(LocalTime.of(14, 0))
                .build();
        schedule.setIsActive(true);

        when(specialtyRepository.getAll()).thenReturn(List.of(noiTongQuat, nhiKhoa));
        when(doctorRepository.findAll()).thenReturn(List.of(bsAn, bsBinh));
        when(doctorRepository.findSchedulesByDoctorId(101)).thenReturn(List.of(schedule));
        when(appointmentRepository.findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(101, tomorrow))
                .thenReturn(List.of());

        ChatTriageRequest request = new ChatTriageRequest();
        request.setUserMessage("Cho tôi xem gợi ý bác sĩ");
        request.setConversationHistory(List.of(
                new ChatMessage("user", "Con tôi bị sốt cao"),
                new ChatMessage("model", "Trẻ nên được khám tại chuyên khoa Nhi khoa.")
        ));

        ChatTriageResponse response = aiTriageService.triage(request);

        assertNotNull(response.getSpecialty());
        assertEquals("Nhi khoa", response.getSpecialty().getName());
        assertEquals(1, response.getSuggestedDoctors().size());
        assertEquals("Trần Thị Bình", response.getSuggestedDoctors().get(0).getFullName());
        assertEquals(2, response.getSuggestedDoctors().get(0).getAvailableSlots().size());
    }

    @Test
    void shouldSuggestDoctorsAcrossSpecialtiesWhenAskedDirectlyWithoutSymptoms() {
        DoctorSchedule schedule = DoctorSchedule.builder()
                .id(3)
                .doctor(bsAn)
                .date(tomorrow)
                .startTime(LocalTime.of(11, 30))
                .endTime(LocalTime.of(13, 30))
                .build();
        schedule.setIsActive(true);

        when(doctorRepository.findAll()).thenReturn(List.of(bsAn, bsBinh));
        when(doctorRepository.findSchedulesByDoctorId(100)).thenReturn(List.of(schedule));
        when(doctorRepository.findSchedulesByDoctorId(101)).thenReturn(List.of());
        when(appointmentRepository.findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(100, tomorrow))
                .thenReturn(List.of());

        ChatTriageRequest request = new ChatTriageRequest();
        request.setUserMessage("Cho tôi xem gợi ý bác sĩ và lịch trống");

        ChatTriageResponse response = aiTriageService.triage(request);

        assertNull(response.getSpecialty());
        assertEquals(2, response.getSuggestedDoctors().size());
        // Bác sĩ có lịch trống gần nhất được ưu tiên lên đầu
        DoctorCardDto first = response.getSuggestedDoctors().get(0);
        assertEquals("Nguyễn Văn An", first.getFullName());
        // Bỏ qua giờ nghỉ trưa 12:00 và 12:30 -> còn 11:30 và 13:00
        assertEquals(List.of(LocalTime.of(11, 30), LocalTime.of(13, 0)),
                first.getAvailableSlots().stream().map(DoctorCardDto.AvailableSlot::getStartTime).toList());
    }
}

