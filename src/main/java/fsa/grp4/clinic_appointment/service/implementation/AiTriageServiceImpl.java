package fsa.grp4.clinic_appointment.service.implementation;

import com.fasterxml.jackson.databind.ObjectMapper;
import fsa.grp4.clinic_appointment.dto.ai.ChatMessage;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageRequest;
import fsa.grp4.clinic_appointment.dto.ai.ChatTriageResponse;
import fsa.grp4.clinic_appointment.dto.ai.DoctorCardDto;
import fsa.grp4.clinic_appointment.dto.specialty.SpecialtyResponse;
import fsa.grp4.clinic_appointment.entity.Appointment;
import fsa.grp4.clinic_appointment.entity.AppointmentStatus;
import fsa.grp4.clinic_appointment.entity.Doctor;
import fsa.grp4.clinic_appointment.entity.DoctorSchedule;
import fsa.grp4.clinic_appointment.entity.Specialty;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.ISpecialtyRepository;
import fsa.grp4.clinic_appointment.service.contract.IAiTriageService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Dịch vụ tư vấn AI nội bộ — Phân tích triệu chứng, gợi ý chuyên khoa, bác sĩ,
 * ngày khám gần nhất đã được lễ tân lên lịch và các khung giờ còn trống trong ngày đó.
 */
@Service
public class AiTriageServiceImpl implements IAiTriageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AiTriageServiceImpl.class);

    private static final int MAX_SUGGESTED_DOCTORS = 6;
    private static final int SLOT_DURATION_MINUTES = 30;
    private static final int LUNCH_BREAK_HOUR      = 12;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private static final String DISCLAIMER =
            "Đây chỉ là gợi ý ban đầu, không thay thế chẩn đoán của bác sĩ. Hãy đến khám trực tiếp để được tư vấn chính xác.";

    // ── Từ khóa phân loại theo chuyên khoa (bao gồm tên chuyên khoa & triệu chứng) ──

    private static final List<String> NOI_TONG_QUAT = List.of(
        "nội tổng quát", "khoa nội", "bác sĩ nội", "khám nội",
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
        "nhi khoa", "khoa nhi", "bác sĩ nhi", "khám nhi",
        "trẻ em", "trẻ nhỏ", "con tôi", "bé", "em bé", "trẻ sơ sinh", "sơ sinh", "trẻ con",
        "bé bị", "con bị", "bé sốt", "bé ho", "bé khóc", "bé quấy",
        "nhi", "trẻ", "cháu", "con gái", "con trai",
        "tiêm chủng", "vaccine", "vắc xin", "còi xương", "suy dinh dưỡng",
        "phát triển", "chiều cao", "cân nặng trẻ", "bé không ăn", "biếng ăn",
        "tay chân miệng", "thủy đậu", "sởi", "quai bị", "rubella",
        "viêm phổi trẻ", "viêm phế quản trẻ", "hen suyễn trẻ"
    );

    private static final List<String> SAN_PHU_KHOA = List.of(
        "sản - phụ khoa", "sản phụ khoa", "khoa sản", "bác sĩ sản", "bác sĩ phụ khoa", "khám sản", "khám phụ khoa",
        "kinh nguyệt", "kinh", "chu kỳ kinh", "rối loạn kinh nguyệt", "kinh không đều",
        "mang thai", "thai", "thai kỳ", "bầu", "có bầu", "thai nhi",
        "phụ khoa", "khí hư", "viêm âm đạo", "nấm âm đạo", "ngứa vùng kín",
        "đau vùng kín", "đau bụng dưới", "đau bụng dưới phụ nữ", "u xơ tử cung", "u nang buồng trứng",
        "buồng trứng", "tử cung", "cổ tử cung", "vòi trứng",
        "sinh đẻ", "sinh con", "sau sinh", "hậu sản", "tiền sản giật",
        "mãn kinh", "tiền mãn kinh", "bốc hỏa", "osteoporosis phụ nữ",
        "kế hoạch gia đình", "tránh thai", "vô sinh", "hiếm muộn", "thụ tinh",
        "siêu âm thai", "khám thai", "nhau thai", "ối", "chuyển dạ",
        "tuyến vú", "đau ngực phụ nữ", "u vú", "tiết dịch núm vú"
    );

    private static final List<String> TAI_MUI_HONG = List.of(
        "tai mũi họng", "khoa tai mũi họng", "bác sĩ tai mũi họng", "tmh",
        "tai", "đau tai", "ù tai", "nghe kém", "điếc", "chảy dịch tai", "viêm tai",
        "mũi", "ngạt mũi", "chảy mũi", "sổ mũi", "viêm mũi", "viêm xoang", "xoang",
        "nghẹt mũi", "mũi không ngửi được", "mất khứu giác",
        "họng", "đau họng", "viêm họng", "viêm amidan", "amidan", "nuốt đau",
        "khàn tiếng", "khàn giọng", "mất tiếng", "khó nuốt", "cổ họng",
        "thanh quản", "viêm thanh quản", "polyp dây thanh",
        "chảy máu mũi", "hắt hơi", "ngứa mũi", "ngứa họng",
        "viêm va", "phì đại va", "phì đại amidan",
        "nội soi tai mũi họng", "dị vật tai", "dị vật mũi", "dị vật họng"
    );

    // ── Từ khóa yêu cầu gợi ý bác sĩ / xem lịch khám ─────────────────────────
    private static final List<String> DOCTOR_REQUEST_KEYWORDS = List.of(
        "bác sĩ", "bac si", "bs", "gợi ý", "goi y", "đề xuất", "danh sách",
        "lịch khám", "lich kham", "lịch trống", "lich trong", "ca làm", "ca khám",
        "khung giờ", "giờ khám", "ngày khám", "đặt lịch", "dat lich",
        "ai khám", "khám được", "còn trống", "trống lịch"
    );

    // ── Từ khóa chủ đề ngoài y tế (OFF_TOPIC) ────────────────────────────────
    private static final List<String> OFF_TOPIC_KEYWORDS = List.of(
        "thời tiết", "bóng đá", "phim", "nhạc", "nấu ăn", "công thức", "du lịch",
        "xe hơi", "xe máy", "điện thoại", "máy tính", "giá cả", "tỷ giá", "chứng khoán",
        "bạn là ai", "bạn tên gì"
    );

    // ── Từ khóa chào hỏi ─────────────────────────────────────────────────────
    private static final List<String> GREETING_KEYWORDS = List.of(
        "xin chào", "chào", "hello", "hi", "helo", "alo"
    );

    private static final Map<String, Pattern> KEYWORD_PATTERN_CACHE = new ConcurrentHashMap<>();

    // ── Các phụ thuộc ─────────────────────────────────────────────────────────
    private final ISpecialtyRepository   specialtyRepository;
    private final IDoctorRepository      doctorRepository;
    private final IAppointmentRepository appointmentRepository;
    private final ObjectMapper           objectMapper;

    public AiTriageServiceImpl(
            ISpecialtyRepository   specialtyRepository,
            IDoctorRepository      doctorRepository,
            IAppointmentRepository appointmentRepository,
            ObjectMapper           objectMapper) {
        this.specialtyRepository   = specialtyRepository;
        this.doctorRepository      = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.objectMapper          = objectMapper;
    }

    // =========================================================================
    // API CÔNG KHAI — Không streaming
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ChatTriageResponse triage(ChatTriageRequest request) {
        return processMessage(request.getUserMessage(), request.getConversationHistory());
    }

    // =========================================================================
    // API CÔNG KHAI — Streaming SSE (dùng cùng logic nội bộ)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public SseEmitter triageStream(ChatTriageRequest request) {
        SseEmitter emitter = new SseEmitter(30_000L);
        emitter.onTimeout(() -> LOGGER.warn("[Triage] SSE emitter hết thời gian chờ"));

        try {
            ChatTriageResponse response = processMessage(request.getUserMessage(), request.getConversationHistory());

            if (response.getReplyText() != null && !response.getReplyText().isBlank()) {
                emitter.send(SseEmitter.event()
                        .name("text")
                        .data(response.getReplyText()));
            }

            boolean hasRecommendation = response.getSpecialty() != null
                    || (response.getSuggestedDoctors() != null && !response.getSuggestedDoctors().isEmpty());

            StreamResultPayload payload = StreamResultPayload.builder()
                    .specialty(response.getSpecialty())
                    .suggestedDoctors(response.getSuggestedDoctors())
                    .disclaimer(hasRecommendation ? DISCLAIMER : null)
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
    // LOGIC PHÂN TÍCH TRIỆU CHỨNG & GỢI Ý BÁC SĨ
    // =========================================================================

    private ChatTriageResponse processMessage(String userMessage, List<ChatMessage> history) {
        String msg = normalize(userMessage);
        boolean askingDoctor = isDoctorRequest(msg);
        String detectedSpecialty = detectSpecialty(msg);

        List<Doctor> activeDoctors = findAllActiveDoctors();
        List<Doctor> namedDoctors = findMentionedDoctors(msg, activeDoctors, askingDoctor);

        // 1. Nếu người dùng hỏi đích danh bác sĩ
        if (!namedDoctors.isEmpty()) {
            List<DoctorCardDto> cards = buildDoctorCards(namedDoctors, MAX_SUGGESTED_DOCTORS);
            SpecialtyResponse specialtyResponse = resolveSingleSpecialty(namedDoctors);
            String replyText = buildDirectDoctorReply(cards, null);
            return ChatTriageResponse.builder()
                    .replyText(replyText)
                    .specialty(specialtyResponse)
                    .suggestedDoctors(cards)
                    .build();
        }

        // 2. Chào hỏi đơn thuần
        if (isGreeting(msg) && isShortMessage(msg) && !askingDoctor && detectedSpecialty == null) {
            return ChatTriageResponse.builder()
                    .replyText("Xin chào! Tôi là trợ lý tư vấn Minh Ngọc 👋\n\n" +
                               "Bạn có thể mô tả triệu chứng để tôi gợi ý chuyên khoa phù hợp, " +
                               "hoặc hỏi trực tiếp về bác sĩ và lịch khám trống gần nhất.")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        // 3. Ngoài chủ đề y tế (chỉ khi không có dấu hiệu hỏi triệu chứng / bác sĩ)
        if (isOffTopic(msg) && detectedSpecialty == null && !askingDoctor) {
            return ChatTriageResponse.builder()
                    .replyText("Xin lỗi, tôi chỉ có thể tư vấn về triệu chứng sức khỏe, chuyên khoa và gợi ý bác sĩ kèm lịch khám trống. " +
                               "Bạn hãy mô tả triệu chứng hoặc hỏi về bác sĩ để tôi hỗ trợ nhé! 😊")
                    .specialty(null)
                    .suggestedDoctors(Collections.emptyList())
                    .build();
        }

        // 4. Nếu câu hiện tại chưa nêu chuyên khoa nhưng đang hỏi bác sĩ/lịch khám -> thử lấy chuyên khoa từ lịch sử hội thoại
        if (detectedSpecialty == null && askingDoctor) {
            detectedSpecialty = detectSpecialtyFromHistory(history);
        }

        // 5. Nếu xác định được chuyên khoa -> trả về chuyên khoa + danh sách bác sĩ thuộc chuyên khoa đó
        if (detectedSpecialty != null) {
            Optional<Specialty> matchedSpecialty = findSpecialtyByName(detectedSpecialty);
            if (matchedSpecialty.isEmpty()) {
                LOGGER.warn("[Triage] Chuyên khoa '{}' không tìm thấy trong DB", detectedSpecialty);
                return ChatTriageResponse.builder()
                        .replyText("Phòng khám hiện tại chưa có thông tin về chuyên khoa phù hợp. " +
                                   "Vui lòng liên hệ trực tiếp để được tư vấn thêm.")
                        .specialty(null)
                        .suggestedDoctors(Collections.emptyList())
                        .build();
            }

            Specialty specialty = matchedSpecialty.get();
            List<Doctor> specialtyDoctors = activeDoctors.stream()
                    .filter(d -> d.getSpecialty() != null && d.getSpecialty().getId() == specialty.getId())
                    .toList();

            List<DoctorCardDto> doctors = buildDoctorCards(specialtyDoctors, MAX_SUGGESTED_DOCTORS);
            String replyText = askingDoctor && detectSpecialty(msg) == null
                    ? buildDirectDoctorReply(doctors, specialty.getName())
                    : buildSpecialtyReplyText(specialty.getName(), doctors);

            return ChatTriageResponse.builder()
                    .replyText(replyText)
                    .specialty(new SpecialtyResponse(specialty.getId(), specialty.getName(), specialty.getDescription()))
                    .suggestedDoctors(doctors)
                    .build();
        }

        // 6. Người dùng hỏi gợi ý bác sĩ / lịch khám chung (không nêu chuyên khoa hay triệu chứng)
        if (askingDoctor) {
            List<DoctorCardDto> doctors = buildDoctorCards(activeDoctors, MAX_SUGGESTED_DOCTORS);
            return ChatTriageResponse.builder()
                    .replyText(buildGeneralDoctorReply(doctors))
                    .specialty(null)
                    .suggestedDoctors(doctors)
                    .build();
        }

        // 7. Chưa nhận diện được triệu chứng hoặc nhu cầu
        return ChatTriageResponse.builder()
                .replyText("Phòng khám hiện tại có 4 chuyên khoa: Nội tổng quát, Nhi khoa, Sản - Phụ khoa và Tai Mũi Họng.\n\n" +
                           "Triệu chứng bạn mô tả chưa rõ hoặc chưa thuộc các chuyên khoa trên. " +
                           "Bạn có thể mô tả cụ thể hơn hoặc nhắn \"gợi ý bác sĩ\" để xem danh sách bác sĩ và lịch khám gần nhất.")
                .specialty(null)
                .suggestedDoctors(Collections.emptyList())
                .build();
    }

    // ── Khớp từ khóa & ngữ cảnh ───────────────────────────────────────────────

    private String detectSpecialty(String msg) {
        if (msg.isBlank()) return null;
        // Ưu tiên tên chuyên khoa rõ ràng trước nếu người dùng nhắc trực tiếp
        if (matchesAny(msg, List.of("nhi khoa", "khoa nhi", "bác sĩ nhi", "khám nhi"))) return "Nhi khoa";
        if (matchesAny(msg, List.of("sản - phụ khoa", "sản phụ khoa", "khoa sản", "bác sĩ sản", "bác sĩ phụ khoa", "khám sản", "khám phụ khoa"))) {
            return "Sản - Phụ khoa";
        }
        if (matchesAny(msg, List.of("tai mũi họng", "khoa tai mũi họng", "bác sĩ tai mũi họng", "tmh"))) {
            return "Tai Mũi Họng";
        }
        if (matchesAny(msg, List.of("nội tổng quát", "khoa nội", "bác sĩ nội", "khám nội"))) {
            return "Nội tổng quát";
        }

        // Khớp triệu chứng theo thứ tự ưu tiên
        if (matchesAny(msg, NHI_KHOA))      return "Nhi khoa";
        if (matchesAny(msg, SAN_PHU_KHOA))  return "Sản - Phụ khoa";
        if (matchesAny(msg, TAI_MUI_HONG))  return "Tai Mũi Họng";
        if (matchesAny(msg, NOI_TONG_QUAT)) return "Nội tổng quát";
        return null;
    }

    private String detectSpecialtyFromHistory(List<ChatMessage> history) {
        if (history == null || history.isEmpty()) return null;
        for (int i = history.size() - 1; i >= 0; i--) {
            ChatMessage item = history.get(i);
            if (item == null || item.getContent() == null) continue;
            String found = detectSpecialty(normalize(item.getContent()));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private List<Doctor> findMentionedDoctors(String msg, List<Doctor> activeDoctors, boolean askingDoctor) {
        if (msg.isBlank()) return Collections.emptyList();

        List<Doctor> matched = new ArrayList<>();
        for (Doctor doctor : activeDoctors) {
            if (doctor.getUser() == null || doctor.getUser().getFullName() == null) continue;
            String fullName = normalize(doctor.getUser().getFullName());
            if (fullName.isBlank()) continue;

            if (containsKeyword(msg, fullName)) {
                matched.add(doctor);
                continue;
            }

            if (askingDoctor) {
                String[] parts = fullName.split("\\s+");
                if (parts.length >= 2) {
                    String lastTwoWords = parts[parts.length - 2] + " " + parts[parts.length - 1];
                    if (containsKeyword(msg, lastTwoWords)) {
                        matched.add(doctor);
                    }
                }
            }
        }
        return matched;
    }

    private boolean isDoctorRequest(String msg) {
        return matchesAny(msg, DOCTOR_REQUEST_KEYWORDS);
    }

    private boolean isOffTopic(String msg) {
        return matchesAny(msg, OFF_TOPIC_KEYWORDS);
    }

    private boolean isGreeting(String msg) {
        return matchesAny(msg, GREETING_KEYWORDS);
    }

    private boolean matchesAny(String msg, List<String> keywords) {
        return keywords.stream().anyMatch(kw -> containsKeyword(msg, kw));
    }

    private boolean containsKeyword(String msg, String keyword) {
        if (msg.isBlank() || keyword == null || keyword.isBlank()) return false;
        Pattern pattern = KEYWORD_PATTERN_CACHE.computeIfAbsent(
                keyword,
                kw -> Pattern.compile("(?<!\\p{L})" + Pattern.quote(kw) + "(?!\\p{L})", Pattern.UNICODE_CHARACTER_CLASS)
        );
        return pattern.matcher(msg).find();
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

    // ── Truy vấn DB & tính ngày khám gần nhất + các lịch trống ───────────────

    private List<Doctor> findAllActiveDoctors() {
        return doctorRepository.findAll().stream()
                .filter(d -> !Boolean.FALSE.equals(d.getIsActive()))
                .filter(d -> d.getUser() == null || !Boolean.FALSE.equals(d.getUser().getIsActive()))
                .toList();
    }

    private Optional<Specialty> findSpecialtyByName(String specialtyName) {
        return specialtyRepository.getAll().stream()
                .filter(s -> containsIgnoreCase(s.getName(), specialtyName))
                .findFirst();
    }

    private SpecialtyResponse resolveSingleSpecialty(List<Doctor> doctors) {
        Set<Integer> specialtyIds = doctors.stream()
                .map(Doctor::getSpecialty)
                .filter(Objects::nonNull)
                .map(Specialty::getId)
                .collect(Collectors.toSet());

        if (specialtyIds.size() != 1) return null;

        Specialty specialty = doctors.get(0).getSpecialty();
        return new SpecialtyResponse(specialty.getId(), specialty.getName(), specialty.getDescription());
    }

    private List<DoctorCardDto> buildDoctorCards(List<Doctor> doctors, int limit) {
        LocalDate today = LocalDate.now();
        LocalTime now   = LocalTime.now();

        return doctors.stream()
                .map(doctor -> buildDoctorCard(doctor, today, now))
                .sorted(Comparator
                        .comparing((DoctorCardDto d) -> d.getAvailableSlots() == null || d.getAvailableSlots().isEmpty())
                        .thenComparing(DoctorCardDto::getNearestWorkDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparingInt(DoctorCardDto::getDoctorId))
                .limit(limit)
                .collect(Collectors.toList());
    }

    private DoctorCardDto buildDoctorCard(Doctor doctor, LocalDate today, LocalTime now) {
        List<DoctorSchedule> upcomingSchedules = doctorRepository.findSchedulesByDoctorId(doctor.getId()).stream()
                .filter(s -> !Boolean.FALSE.equals(s.getIsActive()))
                .filter(s -> s.getDate() != null && !s.getDate().isBefore(today))
                .sorted(Comparator.comparing(DoctorSchedule::getDate)
                        .thenComparing(DoctorSchedule::getStartTime))
                .toList();

        DoctorSchedule nearestSchedule = null;
        List<DoctorCardDto.AvailableSlot> nearestDaySlots = Collections.emptyList();

        // Ưu tiên ngày khám gần nhất còn ít nhất 1 khung giờ trống
        for (DoctorSchedule schedule : upcomingSchedules) {
            List<DoctorCardDto.AvailableSlot> freeSlots = extractAvailableSlots(doctor.getId(), schedule, today, now);
            if (!freeSlots.isEmpty()) {
                nearestSchedule = schedule;
                nearestDaySlots = freeSlots;
                break;
            }
        }

        // Nếu mọi ngày đã lên lịch đều kín chỗ hoặc đã hết giờ trong ngày hôm nay -> vẫn lấy ngày gần nhất đã lên lịch
        if (nearestSchedule == null && !upcomingSchedules.isEmpty()) {
            nearestSchedule = upcomingSchedules.stream()
                    .filter(s -> !s.getDate().equals(today) || s.getEndTime().isAfter(now))
                    .findFirst()
                    .orElse(upcomingSchedules.get(0));
        }

        Specialty specialty = doctor.getSpecialty();

        return DoctorCardDto.builder()
                .doctorId(doctor.getId())
                .specialtyId(specialty != null ? specialty.getId() : 0)
                .fullName(doctor.getUser() != null ? doctor.getUser().getFullName() : "N/A")
                .specialtyName(specialty != null ? specialty.getName() : "")
                .experience(doctor.getExperience())
                .avaUrl(doctor.getAvaUrl())
                .fee(doctor.getFee() != null ? doctor.getFee() : BigDecimal.ZERO)
                .nearestWorkDate(nearestSchedule != null ? nearestSchedule.getDate() : null)
                .shiftStartTime(nearestSchedule != null ? nearestSchedule.getStartTime() : null)
                .shiftEndTime(nearestSchedule != null ? nearestSchedule.getEndTime() : null)
                .availableSlots(nearestDaySlots)
                .build();
    }

    private List<DoctorCardDto.AvailableSlot> extractAvailableSlots(
            int doctorId,
            DoctorSchedule schedule,
            LocalDate today,
            LocalTime now) {

        if (schedule.getStartTime() == null || schedule.getEndTime() == null
                || !schedule.getStartTime().isBefore(schedule.getEndTime())) {
            return Collections.emptyList();
        }

        Set<LocalTime> bookedTimes = appointmentRepository
                .findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(doctorId, schedule.getDate())
                .stream()
                .filter(a -> a.getStatus() != AppointmentStatus.CANCELLED
                        && a.getStatus() != AppointmentStatus.REJECTED)
                .map(Appointment::getAppointmentTime)
                .collect(Collectors.toSet());

        List<DoctorCardDto.AvailableSlot> slots = new ArrayList<>();
        LocalTime cursor = schedule.getStartTime();
        boolean isToday = schedule.getDate().equals(today);

        while (cursor.isBefore(schedule.getEndTime())) {
            LocalTime next = cursor.plusMinutes(SLOT_DURATION_MINUTES);
            LocalTime slotEnd = next.isAfter(schedule.getEndTime()) ? schedule.getEndTime() : next;

            boolean isLunchBreak = cursor.getHour() == LUNCH_BREAK_HOUR;
            boolean isPastToday = isToday && !cursor.isAfter(now);
            boolean isBooked = bookedTimes.contains(cursor);

            if (!isLunchBreak && !isPastToday && !isBooked) {
                slots.add(DoctorCardDto.AvailableSlot.builder()
                        .date(schedule.getDate())
                        .startTime(cursor)
                        .endTime(slotEnd)
                        .build());
            }

            cursor = next;
        }

        return slots;
    }

    // ── Xây dựng nội dung phản hồi ───────────────────────────────────────────

    private String buildSpecialtyReplyText(String specialtyName, List<DoctorCardDto> doctors) {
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

        if (doctors.isEmpty()) {
            return intro + "\n\nHiện tại chưa có bác sĩ thuộc chuyên khoa này trong hệ thống. Vui lòng liên hệ phòng khám để được hỗ trợ.";
        }

        return intro + "\n\nDưới đây là gợi ý " + doctors.size() + " bác sĩ " + specialtyName
                + " kèm ngày khám gần nhất và các lịch trống trong ngày:\n"
                + formatDoctorSummaryLines(doctors);
    }

    private String buildDirectDoctorReply(List<DoctorCardDto> doctors, String specialtyName) {
        if (doctors.isEmpty()) {
            return specialtyName != null
                    ? "Hiện tại chưa có bác sĩ nào thuộc chuyên khoa " + specialtyName + " trong hệ thống."
                    : "Hiện tại chưa tìm thấy bác sĩ phù hợp trong hệ thống.";
        }

        String header = specialtyName != null
                ? "Dưới đây là thông tin các bác sĩ chuyên khoa " + specialtyName
                + " cùng ngày khám gần nhất đã được lễ tân lên lịch và các lịch trống trong ngày:"
                : "Dưới đây là thông tin bác sĩ cùng ngày khám gần nhất đã được lễ tân lên lịch và các lịch trống trong ngày:";

        return header + "\n" + formatDoctorSummaryLines(doctors);
    }

    private String buildGeneralDoctorReply(List<DoctorCardDto> doctors) {
        if (doctors.isEmpty()) {
            return "Hiện tại phòng khám chưa có bác sĩ nào được cấu hình trong hệ thống. Vui lòng liên hệ lễ tân để được hỗ trợ.";
        }

        return "Dưới đây là các bác sĩ hiện có tại phòng khám cùng ngày khám gần nhất đã được lễ tân lên lịch và các khung giờ trống trong ngày:\n"
                + formatDoctorSummaryLines(doctors)
                + "\n\n💡 Bạn cũng có thể mô tả triệu chứng để tôi gợi ý đúng chuyên khoa phù hợp hơn.";
    }

    private String formatDoctorSummaryLines(List<DoctorCardDto> doctors) {
        return doctors.stream()
                .map(d -> {
                    StringBuilder line = new StringBuilder("• BS. ")
                            .append(d.getFullName())
                            .append(" (").append(d.getSpecialtyName()).append(")");

                    if (d.getNearestWorkDate() != null) {
                        line.append(" — Ngày khám gần nhất: ")
                                .append(d.getNearestWorkDate().format(DATE_FORMATTER));
                        if (d.getShiftStartTime() != null && d.getShiftEndTime() != null) {
                            line.append(" (Ca ")
                                    .append(d.getShiftStartTime().format(TIME_FORMATTER))
                                    .append("–")
                                    .append(d.getShiftEndTime().format(TIME_FORMATTER))
                                    .append(")");
                        }
                        if (d.getAvailableSlots() != null && !d.getAvailableSlots().isEmpty()) {
                            String slotList = d.getAvailableSlots().stream()
                                    .map(s -> s.getStartTime().format(TIME_FORMATTER))
                                    .collect(Collectors.joining(", "));
                            line.append(" | Còn trống ")
                                    .append(d.getAvailableSlots().size())
                                    .append(" lịch: ")
                                    .append(slotList);
                        } else {
                            line.append(" | Ngày này hiện đã kín lịch");
                        }
                    } else {
                        line.append(" — Chưa có ca làm việc được lễ tân lên lịch");
                    }
                    return line.toString();
                })
                .collect(Collectors.joining("\n"));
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
