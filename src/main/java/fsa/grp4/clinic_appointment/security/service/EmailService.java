package fsa.grp4.clinic_appointment.security.service;

import fsa.grp4.clinic_appointment.entity.Appointment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    public void sendOtpEmail(String to, String otp) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject("Mã OTP xác thực đặt lại mật khẩu");
        message.setText("Mã OTP của bạn là: " + otp + ". Mã này có hiệu lực trong 5 phút.");

        mailSender.send(message);
    }

    public void sendAppointmentConfirmedEmail(Appointment appointment) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(appointment.getPatient().getEmail());
        message.setSubject("Lịch khám đã được xác nhận");
        message.setText(buildAppointmentConfirmedEmailBody(appointment));

        mailSender.send(message);
    }

    private String buildAppointmentConfirmedEmailBody(Appointment appointment) {
        return String.format("""
                Kính gửi %s,

                Lịch khám của bạn đã được xác nhận.

                Bác sĩ: %s
                Chuyên khoa: %s
                Ngày khám: %s
                Giờ khám: %s
                Lý do khám: %s

                Vui lòng đến đúng giờ. Cảm ơn bạn đã sử dụng dịch vụ đặt lịch khám của phòng khám.
                """,
                appointment.getPatient().getFullName(),
                appointment.getDoctor().getUser().getFullName(),
                appointment.getDoctor().getSpecialty().getName(),
                appointment.getAppointmentDate(),
                appointment.getAppointmentTime(),
                appointment.getReason() == null || appointment.getReason().isBlank()
                        ? "Không có"
                        : appointment.getReason());
    }
}
