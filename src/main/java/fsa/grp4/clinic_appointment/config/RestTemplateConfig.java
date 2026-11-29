package fsa.grp4.clinic_appointment.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.Executor;

/**
 * Cấu hình RestTemplate, ObjectMapper, và ThreadPool cho toàn ứng dụng.
 *
 * <p><b>Hai RestTemplate riêng biệt:</b>
 * <ul>
 *   <li>{@code restTemplate}          — dùng cho API call thông thường (có readTimeout)</li>
 *   <li>{@code streamingRestTemplate} — dùng riêng cho SSE streaming (readTimeout = 0 = không giới hạn)</li>
 * </ul>
 *
 * <p>Lý do cần 2 bean: {@code SimpleClientHttpRequestFactory.readTimeout} áp dụng cho
 * từng lần đọc socket. Với SSE streaming, khoảng im lặng giữa các chunk có thể dài
 * hơn 60s nên cần tắt timeout để tránh bị ngắt kết nối giữa chừng.
 */
@Configuration
public class RestTemplateConfig {

    @Value("${gemini.timeout.connect:10000}")
    private int connectTimeout;

    @Value("${gemini.timeout.read:60000}")
    private int readTimeout;

    /**
     * RestTemplate thông thường — dùng cho /triage (non-streaming) và các API khác.
     * Có connect + read timeout để tránh blocking thread vô thời hạn.
     */
    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return new RestTemplate(factory);
    }

    /**
     * RestTemplate dành riêng cho SSE Streaming — readTimeout = 0 (không giới hạn).
     *
     * <p>Giải thích: khi Gemini stream dữ liệu, có thể có khoảng lặng dài giữa các chunk
     * (đặc biệt khi model đang "suy nghĩ"). {@code readTimeout = 0} cho phép chờ
     * vô thời hạn giữa các byte — thread vẫn bị giải phóng bởi {@code SseEmitter.timeout}
     * (70s) ở tầng application.
     */
    @Bean(name = "streamingRestTemplate")
    public RestTemplate streamingRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout); // 10s để thiết lập kết nối
        factory.setReadTimeout(0);                 // 0 = không giới hạn thời gian đọc
        return new RestTemplate(factory);
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * ThreadPool chuyên dụng để xử lý SSE streaming bất đồng bộ.
     * Mỗi request streaming chiếm 1 thread trong pool này.
     */
    @Bean(name = "aiStreamExecutor")
    public Executor aiStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("ai-stream-");
        executor.initialize();
        return executor;
    }
}
