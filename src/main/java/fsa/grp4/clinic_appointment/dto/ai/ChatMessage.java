package fsa.grp4.clinic_appointment.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Đại diện cho một tin nhắn trong lịch sử hội thoại.
 * role: "user" hoặc "model"
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ChatMessage {
    private String role;    // "user" hoặc "model"
    private String content; // Nội dung tin nhắn
}
