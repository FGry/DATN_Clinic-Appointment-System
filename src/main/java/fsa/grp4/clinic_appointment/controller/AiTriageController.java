package fsa.grp4.clinic_appointment.controller;

import fsa.grp4.clinic_appointment.dto.ai.ChatTriageRequest;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageResponse;
import fsa.grp4.clinic_appointment.service.contract.IAiTriageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * REST Controller cho chức năng phân loại triệu chứng AI.
 * Tất cả endpoint PUBLIC — không yêu cầu xác thực.
 */
@RestController
@RequestMapping("/api/v1/ai")
@RequiredArgsConstructor
@Tag(name = "AI Triage", description = "Tư vấn triệu chứng và gợi ý chuyên khoa bằng AI")
public class AiTriageController {

    private final IAiTriageService aiTriageService;

    /**
     * [STREAMING] Phân tích triệu chứng và stream kết quả về client dần dần.
     * <p>SSE events:
     * <ul>
     *   <li>{@code text}   — chunk text giải thích (stream realtime)</li>
     *   <li>{@code result} — JSON: specialty + suggestedDoctors + disclaimer</li>
     *   <li>{@code error}  — thông báo lỗi</li>
     * </ul>
     */
    @PostMapping(value = "/triage/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(
            summary = "Tư vấn triệu chứng AI — Streaming (Khuyến nghị)",
            description = "Stream text từ AI ngay khi có, sau đó gửi thông tin bác sĩ. Trải nghiệm tốt hơn nhiều so với /triage."
    )
    public SseEmitter triageStream(@Valid @RequestBody ChatTriageRequest request) {
        return aiTriageService.triageStream(request);
    }

    /**
     * [NON-STREAMING] Fallback — chờ toàn bộ response rồi mới trả về.
     * Chỉ dùng khi client không hỗ trợ SSE.
     */
    @PostMapping("/triage")
    @Operation(
            summary = "Tư vấn triệu chứng AI — Non-Streaming (Fallback)",
            description = "Trả về toàn bộ response sau khi AI xử lý xong. Dùng /triage/stream để có trải nghiệm tốt hơn."
    )
    public ResponseEntity<ChatTriageResponse> triage(@Valid @RequestBody ChatTriageRequest request) {
        return ResponseEntity.ok(aiTriageService.triage(request));
    }
}
