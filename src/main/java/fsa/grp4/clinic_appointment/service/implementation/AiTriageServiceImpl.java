package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dto.ai.*;
import fsa.grp4.clinic_appointment.dto.specialty.SpecialtyResponse;
import fsa.grp4.clinic_appointment.entity.Doctor;
import fsa.grp4.clinic_appointment.entity.DoctorSchedule;
import fsa.grp4.clinic_appointment.entity.Specialty;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.ISpecialtyRepository;
import fsa.grp4.clinic_appointment.service.contract.IAiTriageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ phân loại AI — Phân tích triệu chứng dựa trên quy tắc (không dùng Gemini API).
 *
 * <p>Hỗ trợ 4 chuyên khoa:
 * <ul>
 *   <li>Nội tổng quát</li>
 *   <li>Nhi khoa</li>
 *   <li>Sản - Phụ khoa</li>
 *   <li>Tai Mũi Họng</li>
 * </ul>
 */
@Service
public class AiTriageServiceImpl implements IAiTriageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiTriageServiceImpl.class);

    private static final int MAX_SLOTS_PER_DOCTOR  = 3;
    private static final int MAX_SUGGESTED_DOCTORS = 4;
    private static final int DAYS_TO_LOOK_AHEAD    = 30;

    private static final String DISCLAIMER =
            "Đây chỉ là gợi ý ban đầu, không thay thế chẩn đoán của bác sĩ. Hãy đến khám trực tiếp để được tư vấn chính xác.";

    // ── Từ khoá phân loại theo chuyên khoa ───────────────────────────────────

    private static final List<String> NOI_TONG_QUAT = List.of(
        "đau đầu", "nhức đầu", "chóng mặt", "mệt mỏi", "sốt", "ho", "cảm cúm", "cúm",
        "đau bụng", "tiêu chảy", "táo bón", "buồn nôn", "nôn", "ói", "khó tiêu", "đầy bụng",
        "trào ngược", "ợ chua", "ợ hơi", "dạ dày", "đau dạ dày", "viêm dạ dày",
        "huyết áp", "cao huyết áp", "tim đập nhanh", "đau ngực", "khó thở", "thở khó",
        "tiểu đường", "đường huyết", "béo phì", "cholesterol", "mỡ máu",
        "đau lưng", "đau cổ", "đau vai", "đau khớp", "khớp gối", "viêm khớp",
        "gan", "thận", "nước tiểu", "phù", "mất ngủ", "ngủ không ngon", "lo âu", "trầm cảm",
        "dị ứng", "nổi mẩn", "ngứa", "phát ban", "thiếu máu", "xanh xao", "nhợt nhạt",
        "sụt cân", "tăng cân", "chán ăn", "ăn không ngon", "đau thượng vị",
        "đau hạ sườn", "gan to", "lách to", "vàng da", "vàng mắt", "cổ trướng"
    );

    private static final List<String> NHI_KHOA = List.of(
        "trẻ em", "trẻ nhỏ", "con tôi", "bé", "em bé", "trẻ sơ sinh", "sơ sinh", "trẻ con",
        "bé bị", "con bị", "bé sốt", "bé ho", "bé khóc", "bé quấy",
        "nhi", "nhi khoa", "trẻ", "cháu", "con gái", "con trai",
        "tiêm chủng", "vaccine", "vắc xin", "còi xương", "suy dinh dưỡng",
        "phát triển", "chiều cao", "cân nặng trẻ", "bé không ăn", "biếng ăn",
        "tay chân miệng", "thủy đậu", "sởi", "quai bị", "rubella",
        "viêm phổi trẻ", "viêm phế quản trẻ", "hen suyễn trẻ"
    );

    private static final List<String> SAN_PHU_KHOA = List.of(
        "kinh nguyệt", "kinh", "chu kỳ kinh", "rối loạn kinh nguyệt", "kinh không đều",
        "mang thai", "thai", "thai kỳ", "bầu", "có bầu", "thai nhi",
        "phụ khoa", "khí hư", "viêm âm đạo", "nấm âm đạo", "ngứa vùng kín",
        "đau vùng kín", "đau bụng dưới phụ nữ", "u xơ tử cung", "u nang buồng trứng",
        "buồng trứng", "tử cung", "cổ tử cung", "vòi trứng",
        "sinh đẻ", "sinh con", "sau sinh", "hậu sản", "tiền sản giật",
        "mãn kinh", "tiền mãn kinh", "bốc hỏa", "osteoporosis phụ nữ",
        "kế hoạch gia đình", "tránh thai", "vô sinh", "hiếm muộn", "thụ tinh",
        "siêu âm thai", "khám thai", "nhau thai", "ối", "chuyển dạ",
        "ngực", "tuyến vú", "đau ngực phụ nữ", "u vú", "tiết dịch núm vú"
    );

    private static final List<String> TAI_MUI_HONG = List.of(
        "tai", "đau tai", "ù tai", "nghe kém", "điếc", "chảy dịch tai", "viêm tai",
        "mũi", "ngạt mũi", "chảy mũi", "sổ mũi", "viêm mũi", "viêm xoang", "xoang",
        "nghẹt mũi", "mũi không ngửi được", "mất khứu giác",
        "họng", "đau họng", "viêm họng", "viêm amidan", "amidan", "nuốt đau",
        "khàn tiếng", "khàn giọng", "mất tiếng", "khó nuốt", "cổ họng",
        "thanh quản", "viêm thanh quản", "polyp dây thanh",
        "chảy máu mũi", "hắt hơi", "ngứa mũi", "ngứa họng",
        "viêm VA", "VA", "phì đại VA", "phì đại amidan",
        "nội soi tai mũi họng", "dị vật tai", "dị vật mũi", "dị vật họng"
    );

    // ── Từ khoá chủ đề ngoài y tế (OFF_TOPIC) ────────────────────────────────
    private static final List<String> OFF_TOPIC_KEYWORDS = List.of(
        "thời tiết", "bóng đá", "phim", "nhạc", "nấu ăn", "công thức", "du lịch",
        "xe", "điện thoại", "máy tính", "giá cả", "tỷ giá", "chứng khoán",
        "xin chào", "hello", "hi ", "bạn là ai", "bạn tên gì"
    );

    // ── Từ khoá chào hỏi ─────────────────────────────────────────────────────
    private static final List<String> GREETING_KEYWORDS = List.of(
        "xin chào", "chào", "hello", "hi", "helo", "alo"
    );

    // ── Các phụ thuộc ─────────────────────────────────────────────────────────
    private final ISpecialtyRepository specialtyRepository;
    private final IDoctorRepository    doctorRepository;
    private final ObjectMapper         objectMapper;

    public AiTriageServiceImpl(
            ISpecialtyRepository specialtyRepository,
            IDoctorRepository    doctorRepository,
            ObjectMapper         objectMapper) {
        this.specialtyRepository = specialtyRepository;
        this.doctorRepository    = doctorRepository;
        this.objectMapper        = objectMapper;
    }

    // =========================================================================
    // API CÔNG KHAI — Không streaming
    // =========================================================================

    @Override
    public ChatTriageResponse triage(ChatTriageRequest request) {
        return processMessage(request.getUserMessage(), request.getConversationHistory());
    }

    // =========================================================================
    // API CÔNG KHAI — Streaming SSE (vẫn giữ endpoint, dùng rule-based thay Gemini)
    // =========================================================================

    @Override
    public SseEmitter triageStream(ChatTriageRequest request) {
        SseEmitter emitter = new SseEmitter(30_000L);
        emitter.onTimeout(() -> LOGGER.warn("[Triage] SSE emitter hết thời gian chờ"));

        try {
            ChatTriageResponse response = processMessage(request.getUserMessage(), request.getConversationHistory());

            // Gửi text chunk
            if (response.getReplyText() != null && !response.getReplyText().isBlank()) {
                emitter.send(SseEmitter.event()
                        .name("text")
                        .data(response.getReplyText()));
            }

            // Xây dựng payload kết quả
            StreamResultPayload payload = StreamResultPayload.builder()
                    .specialty(response.getSpecialty())
                    .suggestedDoctors(response.getSuggestedDoctors())
                    .disclaimer(response.getSpecialty() != null ? DISCLAIMER : null)
                    .build();

            emitter.send(SseEmitter.event()
                    .name("result")
                    .data(objectMapper.writeValueAsString(payload)));

            emitter.complete();

        } catch (IOException e) {
            LOGGER.error("[Triage] Lỗi SSE: {}", e.getMessage());
            try {
                emitter.send(SseEmitter.event().name("error").data("Có lỗi xảy ra. Vui lòng thử lại."));
                emitter.complete();
            } catch (IOException ex) {
                emitter.completeWithError(ex);
            }
        }

        return emitter;
    }

    // =========================================================================
    // LOGIC PHÂN TÍCH DỰA TRÊN QUY TẮC
    // =========================================================================

    private ChatTriageResponse processMessage(String userMessage, List<ChatMessage> history) {
        String msg = normalize(userMessage);

        // 1. Kiểm tra greeting
        if (isGreeting(msg) && isShortMessage(msg)) {
            return ChatTriageResponse.builder()
                    .replyText("Xin chào! Tôi là trợ lý tư vấn Minh Ngọc 👋\n\n" +
                               "Hãy mô tả triệu chứng hoặc vấn đề sức khỏe của bạn, " +
                               "tôi sẽ gợi ý chuyên khoa phù hợp và danh sách bác sĩ có thể giúp bạn.")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        // 2. Kiểm tra off-topic
        if (isOffTopic(msg)) {
            return ChatTriageResponse.builder()
                    .replyText("Xin lỗi, tôi chỉ có thể tư vấn về các vấn đề sức khỏe và triệu chứng bệnh. " +
                               "Bạn hãy mô tả triệu chứng sức khỏe để tôi hỗ trợ nhé! 😊")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        // 3. Phân loại chuyên khoa theo từ khoá
        String detectedSpecialty = detectSpecialty(msg);

        if (detectedSpecialty == null) {
            return ChatTriageResponse.builder()
                    .replyText("Phòng khám hiện tại có 4 chuyên khoa: Nội tổng quát, Nhi khoa, Sản - Phụ khoa và Tai Mũi Họng.\n\n" +
                               "Triệu chứng bạn mô tả chưa rõ hoặc chưa thuộc các chuyên khoa trên. " +
                               "Vui lòng mô tả cụ thể hơn hoặc liên hệ trực tiếp với phòng khám để được tư vấn thêm.")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        // 4. Tìm specialty trong DB
        List<Specialty> specialties = specialtyRepository.getAll();
        Optional<Specialty> matched = specialties.stream()
                .filter(s -> containsIgnoreCase(s.getName(), detectedSpecialty))
                .findFirst();

        if (matched.isEmpty()) {
            LOGGER.warn("[Triage] Chuyên khoa '{}' không tìm thấy trong DB", detectedSpecialty);
            return ChatTriageResponse.builder()
                    .replyText("Phòng khám hiện tại chưa có thông tin về chuyên khoa phù hợp. " +
                               "Vui lòng liên hệ trực tiếp để được tư vấn thêm.")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        Specialty specialty = matched.get();
        List<DoctorCardDto> doctors = buildDoctorCards(specialty);

        String replyText = buildReplyText(detectedSpecialty, msg, doctors.size());

        return ChatTriageResponse.builder()
                .replyText(replyText)
                .specialty(new SpecialtyResponse(specialty.getId(), specialty.getName(), specialty.getDescription()))
                .suggestedDoctors(doctors)
                .build();
    }

    // ── Khớp từ khoá ─────────────────────────────────────────────────────────

    private String detectSpecialty(String msg) {
        // Ưu tiên Nhi khoa trước (vì có từ "bé/con" rõ ràng)
        if (matchesAny(msg, NHI_KHOA))      return "Nhi khoa";
        if (matchesAny(msg, SAN_PHU_KHOA))  return "Sản - Phụ khoa";
        if (matchesAny(msg, TAI_MUI_HONG))  return "Tai Mũi Họng";
        if (matchesAny(msg, NOI_TONG_QUAT)) return "Nội tổng quát";
        return null;
    }

    private boolean matchesAny(String msg, List<String> keywords) {
        return keywords.stream().anyMatch(kw -> msg.contains(kw));
    }

    private boolean isOffTopic(String msg) {
        return OFF_TOPIC_KEYWORDS.stream().anyMatch(kw -> msg.contains(kw));
    }

    private boolean isGreeting(String msg) {
        return GREETING_KEYWORDS.stream().anyMatch(kw -> msg.contains(kw));
    }

    private boolean isShortMessage(String msg) {
        return msg.length() < 30;
    }

    private String normalize(String text) {
        return text == null ? "" : text.toLowerCase().trim();
    }

    private boolean containsIgnoreCase(String source, String target) {
        return source != null && source.toLowerCase().contains(target.toLowerCase());
    }

    // ── Xây dựng nội dung phản hồi ───────────────────────────────────────────

    private String buildReplyText(String specialtyName, String msg, int doctorCount) {
        String intro = switch (specialtyName) {
            case "Nội tổng quát" ->
                "Dựa trên triệu chứng bạn mô tả, bạn nên khám tại chuyên khoa Nội tổng quát. " +
                "Chuyên khoa này phụ trách các bệnh lý về tiêu hóa, tim mạch, hô hấp, cơ xương khớp và nhiều bệnh lý nội khoa khác.";
            case "Nhi khoa" ->
                "Dựa trên thông tin bạn cung cấp, trẻ nên được khám tại chuyên khoa Nhi khoa. " +
                "Các bác sĩ Nhi khoa có chuyên môn sâu về sức khỏe và bệnh lý ở trẻ em.";
            case "Sản - Phụ khoa" ->
                "Dựa trên triệu chứng bạn mô tả, bạn nên khám tại chuyên khoa Sản - Phụ khoa. " +
                "Chuyên khoa này phụ trách các vấn đề về thai kỳ, phụ khoa và sức khỏe sinh sản nữ giới.";
            case "Tai Mũi Họng" ->
                "Dựa trên triệu chứng bạn mô tả, bạn nên khám tại chuyên khoa Tai Mũi Họng. " +
                "Chuyên khoa này xử lý các bệnh lý về tai, mũi, họng, thanh quản và xoang.";
            default -> "Bạn nên đến khám tại chuyên khoa " + specialtyName + ".";
        };

        String doctorInfo = doctorCount > 0
            ? "\n\nDưới đây là " + doctorCount + " bác sĩ " + specialtyName + " có lịch khám gần nhất:"
            : "\n\nHiện tại chưa có bác sĩ trống lịch. Vui lòng liên hệ phòng khám để đặt lịch.";

        return intro + doctorInfo;
    }

    // =========================================================================
    // HÀM HỖ TRỢ — Truy vấn cơ sở dữ liệu
    // =========================================================================

    private List<DoctorCardDto> buildDoctorCards(Specialty specialty) {
        LocalDate today    = LocalDate.now();
        LocalDate deadline = today.plusDays(DAYS_TO_LOOK_AHEAD);

        return doctorRepository.findAll().stream()
                .filter(d -> d.getSpecialty() != null && d.getSpecialty().getId() == specialty.getId())
                .filter(d -> d.getIsActive() != null && d.getIsActive())
                .limit(MAX_SUGGESTED_DOCTORS)
                .map(doctor -> {
                    List<DoctorCardDto.AvailableSlot> slots = doctorRepository
                            .findSchedulesByDoctorId(doctor.getId()).stream()
                            .filter(s -> !s.getDate().isBefore(today) && !s.getDate().isAfter(deadline))
                            .sorted(Comparator.comparing(DoctorSchedule::getDate)
                                    .thenComparing(DoctorSchedule::getStartTime))
                            .limit(MAX_SLOTS_PER_DOCTOR)
                            .map(s -> DoctorCardDto.AvailableSlot.builder()
                                    .date(s.getDate()).startTime(s.getStartTime()).endTime(s.getEndTime()).build())
                            .collect(Collectors.toList());

                    return DoctorCardDto.builder()
                            .doctorId(doctor.getId())
                            .specialtyId(specialty.getId())
                            .fullName(doctor.getUser() != null ? doctor.getUser().getFullName() : "N/A")
                            .specialtyName(specialty.getName())
                            .experience(doctor.getExperience())
                            .avaUrl(doctor.getAvaUrl())
                            .fee(doctor.getFee() != null ? doctor.getFee() : BigDecimal.ZERO)
                            .availableSlots(slots)
                            .build();
                })
                .collect(Collectors.toList());
    }

    // =========================================================================
    // DTO NỘI BỘ — Payload của SSE event "result"
    // =========================================================================

    @Data @Builder @AllArgsConstructor @NoArgsConstructor
    public static class StreamResultPayload {
        private SpecialtyResponse   specialty;
        private List<DoctorCardDto> suggestedDoctors;
        private String              disclaimer;
    }
}
