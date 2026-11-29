package fsa.grp4.clinic_appointment.dto.ai;

import fsa.grp4.clinic_appointment.dto.specialty.SpecialtyResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response DTO trả về cho ReactJS Frontend.
 * Chứa toàn bộ thông tin cần thiết để render UI chatbot.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChatTriageResponse {

    /** Lời giải thích AI + Medical Disclaimer kết hợp */
    private String replyText;

    /** Thông tin chuyên khoa được gợi ý (null nếu không xác định được) */
    private SpecialtyResponse specialty;

    /** Danh sách bác sĩ thuộc chuyên khoa kèm lịch làm việc gần nhất */
    private List<DoctorCardDto> suggestedDoctors;
}
