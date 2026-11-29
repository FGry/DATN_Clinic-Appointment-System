package fsa.grp4.clinic_appointment.dto.ai;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Thông tin bác sĩ được gợi ý kèm lịch làm việc gần nhất.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DoctorCardDto {

    private int doctorId;
    private int specialtyId;
    private String fullName;
    private String specialtyName;
    private String experience;
    private String avaUrl;
    private BigDecimal fee;

    /** Các lịch làm việc gần nhất còn trống */
    private List<AvailableSlot> availableSlots;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AvailableSlot {
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate date;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime startTime;

        @JsonFormat(pattern = "HH:mm")
        private LocalTime endTime;
    }
}
