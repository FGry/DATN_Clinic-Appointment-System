package fsa.grp4.clinic_appointment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentResponse;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentStatusRequest;
import fsa.grp4.clinic_appointment.dto.doctor.DoctorScheduleRequest;
import fsa.grp4.clinic_appointment.dto.doctor.DoctorScheduleResponse;
import fsa.grp4.clinic_appointment.entity.AppointmentStatus;
import fsa.grp4.clinic_appointment.exception.GlobalExceptionHandler;
import fsa.grp4.clinic_appointment.service.contract.IReceptionistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ReceptionistControllerTest {

    @Mock
    private IReceptionistService receptionistService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        ReceptionistController receptionistController = new ReceptionistController(receptionistService);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        mockMvc = MockMvcBuilders.standaloneSetup(receptionistController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .setMessageConverters(
                        new StringHttpMessageConverter(StandardCharsets.UTF_8),
                        new MappingJackson2HttpMessageConverter(objectMapper)
                )
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("TC06 API: POST /api/receptionist/schedules lưu ca trực 08:00 - 17:30 cho BS. Lê Lan")
    void tc06_createScheduleEndpoint_shouldReturn201() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 12);
        DoctorScheduleRequest request = DoctorScheduleRequest.builder()
                .doctorId(7)
                .date(date)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(17, 30))
                .build();

        DoctorScheduleResponse response = DoctorScheduleResponse.builder()
                .id(501)
                .doctorId(7)
                .doctorName("BS. Lê Lan")
                .date(date)
                .startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(17, 30))
                .build();

        when(receptionistService.createSchedule(any(DoctorScheduleRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/receptionist/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(501))
                .andExpect(jsonPath("$.doctorId").value(7))
                .andExpect(jsonPath("$.doctorName").value("BS. Lê Lan"))
                .andExpect(jsonPath("$.date").value("2026-12-12"))
                .andExpect(jsonPath("$.startTime").value("08:00"))
                .andExpect(jsonPath("$.endTime").value("17:30"));
    }

    @Test
    @DisplayName("TC07 API: Lễ tân lấy danh sách PENDING và PUT /api/receptionist/appointments/{id}/status -> CONFIRMED")
    void tc07_getPendingAndConfirmAppointmentEndpoint_shouldReturn200Confirmed() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 12);
        LocalTime time = LocalTime.of(9, 0);

        AppointmentResponse pendingAppointment = AppointmentResponse.builder()
                .id(301)
                .patientId(10)
                .doctorId(7)
                .patientName("Nguyễn Văn A")
                .doctorName("BS. Lê Lan")
                .specialtyName("Nội khoa")
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.PENDING)
                .build();

        AppointmentResponse confirmedAppointment = AppointmentResponse.builder()
                .id(301)
                .patientId(10)
                .doctorId(7)
                .patientName("Nguyễn Văn A")
                .doctorName("BS. Lê Lan")
                .specialtyName("Nội khoa")
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.CONFIRMED)
                .build();

        when(receptionistService.getAppointments(null)).thenReturn(List.of(pendingAppointment));
        when(receptionistService.updateAppointmentStatus(eq(301), any(AppointmentStatusRequest.class)))
                .thenReturn(confirmedAppointment);

        mockMvc.perform(get("/api/receptionist/appointments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(301))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        AppointmentStatusRequest statusRequest = AppointmentStatusRequest.builder()
                .status(AppointmentStatus.CONFIRMED)
                .build();

        mockMvc.perform(put("/api/receptionist/appointments/301/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(301))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }
}

