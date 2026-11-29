package fsa.grp4.clinic_appointment.dto.doctor;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class DoctorScheduleRequest {
    @NotNull(message = "ID bác sĩ là bắt buộc")
    @Min(value = 1, message = "Vui lòng chọn bác sĩ hợp lệ")
    Integer doctorId;

    @NotNull(message = "Ngày làm việc là bắt buộc")
    LocalDate date;

    @NotNull(message = "Giờ bắt đầu là bắt buộc")
    LocalTime startTime;

    @NotNull(message = "Giờ kết thúc là bắt buộc")
    LocalTime endTime;
}
