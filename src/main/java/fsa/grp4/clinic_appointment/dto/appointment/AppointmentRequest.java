package fsa.grp4.clinic_appointment.dto.appointment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AppointmentRequest {
    Integer patientId;
    String patientName;

    @NotNull(message = "ID bác sĩ là bắt buộc")
    @Min(value = 1, message = "Vui lòng chọn bác sĩ hợp lệ")
    Integer doctorId;

    @NotNull(message = "Ngày hẹn là bắt buộc")
    LocalDate appointmentDate;

    @NotNull(message = "Giờ hẹn là bắt buộc")
    LocalTime appointmentTime;

    String reason;
}
