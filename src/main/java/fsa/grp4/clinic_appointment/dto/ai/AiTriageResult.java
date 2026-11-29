package fsa.grp4.clinic_appointment.dto.ai;

import lombok.Data;

/**
 * POJO parse từ phản hồi JSON của Gemini AI.
 * Đây là kết quả phân tích triệu chứng bệnh nhân.
 */
@Data
public class AiTriageResult {

    /**
     * Tên chuyên khoa được AI gợi ý.
     * Giá trị "UNKNOWN" nếu AI không xác định được chuyên khoa.
     * Giá trị "OFF_TOPIC" nếu câu hỏi không liên quan đến y tế.
     */
    private String suggestedSpecialtyName;

    /** Lời giải thích ngắn gọn, thân thiện về lý do gợi ý chuyên khoa này */
    private String analysisExplanation;

    /** Cảnh báo rủi ro y khoa chuẩn mực */
    private String medicalDisclaimer;
}
