import { apiRequest } from './api';

// ─── Kiểu dữ liệu ────────────────────────────────────────────────────────────

export interface ChatMessage {
  role: 'user' | 'model';
  content: string;
}

export interface AvailableSlot {
  date: string;       // "yyyy-MM-dd"
  startTime: string;  // "HH:mm"
  endTime: string;    // "HH:mm"
}

export interface AiDoctorCard {
  doctorId: number;
  specialtyId: number;
  fullName: string;
  specialtyName: string;
  experience: string;
  avaUrl: string;
  fee: number;
  nearestWorkDate?: string | null;   // "yyyy-MM-dd"
  shiftStartTime?: string | null;    // "HH:mm"
  shiftEndTime?: string | null;      // "HH:mm"
  availableSlots: AvailableSlot[];
}

export interface AiSpecialty {
  id: number;
  name: string;
  description: string;
}

export interface ChatTriageRequest {
  userMessage: string;
  conversationHistory: ChatMessage[];
}

/** Phản hồi của endpoint /triage (không phát trực tiếp) */
export interface ChatTriageResponse {
  replyText: string;
  specialty: AiSpecialty | null;
  suggestedDoctors: AiDoctorCard[];
}

/** Payload của sự kiện SSE "result" từ /triage/stream */
export interface StreamResult {
  specialty: AiSpecialty | null;
  suggestedDoctors: AiDoctorCard[];
  disclaimer: string | null;
}

// ─── Hàm hỗ trợ ──────────────────────────────────────────────────────────────

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? (
  import.meta.env.DEV && window.location.port === '5173'
    ? ''
    : 'http://localhost:8080'
);

/** Lấy header xác thực nếu có. */
const getAuthHeaders = (): Record<string, string> => {
  try {
    const raw = localStorage.getItem('auth');
    if (!raw) return {};
    const session = JSON.parse(raw);
    return session.accessToken
      ? { Authorization: `Bearer ${session.accessToken}` }
      : {};
  } catch {
    return {};
  }
};

// ─── API ─────────────────────────────────────────────────────────────────────

export const aiTriageApi = {
  /** Phương án dự phòng không phát trực tiếp. */
  triage: (request: ChatTriageRequest): Promise<ChatTriageResponse> =>
    apiRequest<ChatTriageResponse>('/api/v1/ai/triage', { method: 'POST', body: request }),
};

/**
 * SSE Phát trực tiếp — gửi từng đoạn văn bản về client ngay lập tức.
 *
 * Callback:
 * - `onTextChunk(chunk)` — đoạn văn bản mới (nối dần vào bong bóng chat)
 * - `onResult(result)`   — dữ liệu có cấu trúc (chuyên khoa + bác sĩ) ở cuối
 * - `onError(msg)`       — thông báo lỗi
 *
 * Trả về AbortController để caller có thể huỷ stream.
 */
export const streamTriage = (
  request: ChatTriageRequest,
  onTextChunk: (chunk: string) => void,
  onResult: (result: StreamResult) => void,
  onError: (message: string) => void,
): AbortController => {
  const controller = new AbortController();

  (async () => {
    try {
      const response = await fetch(`${API_BASE_URL}/api/v1/ai/triage/stream`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...getAuthHeaders(),
        },
        credentials: 'include',
        body: JSON.stringify(request),
        signal: controller.signal,
      });

      if (!response.ok) {
        onError('Dịch vụ tư vấn AI không khả dụng. Vui lòng thử lại.');
        return;
      }

      const reader = response.body!.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      let currentEvent = '';

      while (true) {
        const { done, value } = await reader.read();
        if (done) break;

        // Giải mã và thêm vào buffer
        buffer += decoder.decode(value, { stream: true });

        // Xử lý từng dòng hoàn chỉnh (kết thúc bằng \n)
        const lines = buffer.split('\n');
        // Dòng cuối có thể chưa hoàn chỉnh → giữ lại trong buffer
        buffer = lines.pop() ?? '';

        for (const line of lines) {
          const trimmed = line.trim();
          if (!trimmed) {
            currentEvent = ''; // Đặt lại sau dòng trống (theo đặc tả SSE)
            continue;
          }

          if (trimmed.startsWith('event:')) {
            currentEvent = trimmed.substring(6).trim();
          } else if (trimmed.startsWith('data:')) {
            const data = trimmed.substring(5).trim();
            if (!data) continue;

            switch (currentEvent) {
              case 'text':
                onTextChunk(data);
                break;
              case 'result':
                try {
                  onResult(JSON.parse(data) as StreamResult);
                } catch {
                  // Bỏ qua lỗi phân tích
                }
                break;
              case 'error':
                onError(data);
                break;
            }
          }
        }
      }
    } catch (err) {
      if ((err as Error).name === 'AbortError') return; // Người dùng huỷ → bỏ qua
      onError('Mất kết nối với dịch vụ tư vấn. Vui lòng thử lại.');
    }
  })();

  return controller;
};
