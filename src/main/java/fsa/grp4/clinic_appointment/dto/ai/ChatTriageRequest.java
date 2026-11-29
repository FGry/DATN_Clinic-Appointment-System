package fsa.grp4.clinic_appointment.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Request DTO cho endpoint phân loại triệu chứng AI.
 */
@Data
public class ChatTriageRequest {

    @NotBlank(message = "Tin nhắn không được để trống")
    @Size(max = 2000, message = "Tin nhắn không được vượt quá 2000 ký tự")
    private String userMessage;

    /** Lịch sử các tin nhắn trước đó để AI có ngữ cảnh hội thoại */
    private List<ChatMessage> conversationHistory = new ArrayList<>();
}
