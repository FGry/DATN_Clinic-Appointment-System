package fsa.grp4.clinic_appointment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentRequest;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentResponse;
import fsa.grp4.clinic_appointment.entity.AppointmentStatus;
import fsa.grp4.clinic_appointment.exception.GlobalExceptionHandler;
import fsa.grp4.clinic_appointment.service.contract.IPatientAppointmentService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PatientControllerTest {

    @Mock
    private IPatientAppointmentService patientAppointmentService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        PatientController patientController = new PatientController(patientAppointmentService);

        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        mockMvc = MockMvcBuilders.standaloneSetup(patientController)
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
    @DisplayName("TC05 API: POST /api/patient/appointments trả về 201 Created với lịch hẹn PENDING")
    void tc05_createAppointmentEndpoint_shouldReturn201Pending() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 20);
        LocalTime time = LocalTime.of(9, 0);

        AppointmentRequest request = AppointmentRequest.builder()
                .doctorId(5)
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .build();

        AppointmentResponse response = AppointmentResponse.builder()
                .id(101)
                .patientId(10)
                .doctorId(5)
                .patientName("Nguyễn Văn A")
                .doctorName("BS. Trần Minh")
                .specialtyName("Nội khoa")
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.PENDING)
                .build();

        when(patientAppointmentService.createMyAppointment(any(AppointmentRequest.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/patient/appointments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.doctorName").value("BS. Trần Minh"))
                .andExpect(jsonPath("$.specialtyName").value("Nội khoa"))
                .andExpect(jsonPath("$.appointmentDate").value("2026-12-20"))
                .andExpect(jsonPath("$.appointmentTime").value("09:00"))
                .andExpect(jsonPath("$.reason").value("Đau đầu, chóng mặt"));
    }

    @Test
    @DisplayName("TC08 API: Xem chi tiết và PUT /api/patient/appointments/{id}/cancel chuyển sang CANCELLED")
    void tc08_getAndCancelAppointmentEndpoint_shouldReturn200Cancelled() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 20);
        LocalTime time = LocalTime.of(9, 0);

        AppointmentResponse confirmedDetail = AppointmentResponse.builder()
                .id(201)
                .patientId(10)
                .doctorId(5)
                .patientName("Nguyễn Văn A")
                .doctorName("BS. Trần Minh")
                .specialtyName("Nội khoa")
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.CONFIRMED)
                .build();

        AppointmentResponse cancelledResponse = AppointmentResponse.builder()
                .id(201)
                .patientId(10)
                .doctorId(5)
                .patientName("Nguyễn Văn A")
                .doctorName("BS. Trần Minh")
                .specialtyName("Nội khoa")
                .appointmentDate(date)
                .appointmentTime(time)
                .reason("Đau đầu, chóng mặt")
                .status(AppointmentStatus.CANCELLED)
                .build();

        when(patientAppointmentService.getMyAppointment(201)).thenReturn(confirmedDetail);
        when(patientAppointmentService.cancelMyAppointment(201)).thenReturn(cancelledResponse);

        mockMvc.perform(get("/api/patient/appointments/201"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(201))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(put("/api/patient/appointments/201/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(201))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}

