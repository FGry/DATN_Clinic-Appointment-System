package fsa.grp4.clinic_appointment.service.contract;

import fsa.grp4.clinic_appointment.dto.ai.ChatTriageRequest;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageResponse;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Contract cho AI Triage Service.
 */
public interface IAiTriageService {

    /** Phân tích triệu chứng - trả về response đầy đủ (không streaming). */
    ChatTriageResponse triage(ChatTriageRequest request);

    /**
     * Phân tích triệu chứng - streaming SSE.
     * Text từ AI được stream ngay khi có, bác sĩ gợi ý được gửi cuối cùng.
     * <p>SSE events: {@code text} | {@code result} | {@code error} | {@code done}
     */
    SseEmitter triageStream(ChatTriageRequest request);
}
