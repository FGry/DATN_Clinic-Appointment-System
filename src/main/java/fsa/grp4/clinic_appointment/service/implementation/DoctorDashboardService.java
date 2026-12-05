package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dto.appointment.DoctorAppointmentStatusUpdateRequest;
import fsa.grp4.clinic_appointment.dto.appointment.DoctorAppointmentResponse;
import fsa.grp4.clinic_appointment.dto.doctor.DashboardStatsDTO;
import fsa.grp4.clinic_appointment.dto.patient.DoctorPatientListResponse;
import fsa.grp4.clinic_appointment.entity.Appointment;
import fsa.grp4.clinic_appointment.entity.AppointmentStatus;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.exception.NotFoundException;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DoctorDashboardService {
    @Autowired
    private IAppointmentRepository appointmentRepository;

    public DashboardStatsDTO getDoctorStats(int doctorId) {
        LocalDate today = LocalDate.now();

        long totalToday = appointmentRepository.countByDoctorIdAndAppointmentDate(doctorId, today);

        long completedToday = appointmentRepository.countByDoctorIdAndAppointmentDateAndStatus(
                doctorId, today, AppointmentStatus.COMPLETED);

        long totalPatients = appointmentRepository.countDistinctPatientsByDoctorId(doctorId);

        return DashboardStatsDTO.builder()
                .todaysAppointments(totalToday)
                .completedToday(completedToday)
                .totalPatients(totalPatients)
                .pendingReviews(3)
                .build();
    }

    public List<DoctorAppointmentResponse> getTodaySchedule(int doctorId) {
        return getSchedule(doctorId, LocalDate.now(), false);
    }

    public List<DoctorAppointmentResponse> getSchedule(int doctorId, LocalDate date, boolean all) {
        List<Appointment> list = all
                ? appointmentRepository.findByDoctorIdOrderByAppointmentDateAscAppointmentTimeAsc(doctorId)
                : appointmentRepository.findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(
                        doctorId, date != null ? date : LocalDate.now());

        return list.stream().map(this::toDoctorAppointmentResponse).toList();
    }

    public List<DoctorPatientListResponse> getTodayPatients(int doctorId) {
        LocalDate today = LocalDate.now();
        List<Appointment> appointments = appointmentRepository
                .findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(doctorId, today);

        return appointments.stream().map(app -> {
            int age = 30; // giả lập

            return DoctorPatientListResponse.builder()
                    .time(app.getAppointmentTime())
                .patientName(app.getPatient().getFullName())
                .gender(app.getPatient().isGender() ? "Nam" : "Nữ")
                .age(age)
                    .status(app.getStatus().name())
                .build();
        }).toList();
    }

    @Transactional
    public DoctorAppointmentResponse updateAppointmentStatus(
            int doctorId,
            int appointmentId,
            DoctorAppointmentStatusUpdateRequest request
    ) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lịch khám"));

        if (appointment.getDoctor().getId() != doctorId) {
            throw new NotFoundException("Không tìm thấy lịch khám của bác sĩ này");
        }

        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("Lịch khám đã hoàn thành, không thể chỉnh sửa");
        }

        if (request.getStatus() != AppointmentStatus.COMPLETED) {
            throw new IllegalArgumentException("Bác sĩ chỉ có thể đánh dấu lịch khám là HOÀN THÀNH");
        }

        LocalDateTime scheduledAt = LocalDateTime.of(appointment.getAppointmentDate(), appointment.getAppointmentTime());
        if (LocalDateTime.now().isBefore(scheduledAt)) {
            throw new ConflictException("Chưa đến giờ khám, chưa thể hoàn tất lịch hẹn.");
        }

        String incomingDiagnosis = request.getDiagnosis();
        if (incomingDiagnosis != null) {
            incomingDiagnosis = incomingDiagnosis.trim();
            appointment.setDiagnosis(incomingDiagnosis.isEmpty() ? null : incomingDiagnosis);
        }

        String incomingPrescription = request.getPrescription();
        if (incomingPrescription != null) {
            incomingPrescription = incomingPrescription.trim();
            appointment.setPrescription(incomingPrescription.isEmpty() ? null : incomingPrescription);
        }

        String diagnosisForCompletion = appointment.getDiagnosis();
        if (diagnosisForCompletion == null || diagnosisForCompletion.trim().isEmpty()) {
            throw new IllegalArgumentException("Cần nhập chẩn đoán trước khi hoàn thành lịch khám");
        }

        String prescriptionForCompletion = appointment.getPrescription();
        if (prescriptionForCompletion == null || prescriptionForCompletion.trim().isEmpty()) {
            throw new IllegalArgumentException("Cần nhập đơn thuốc trước khi hoàn thành lịch khám");
        }

        appointment.setStatus(request.getStatus());
        Appointment savedAppointment = appointmentRepository.save(appointment);

        return toDoctorAppointmentResponse(savedAppointment);
    }

    private DoctorAppointmentResponse toDoctorAppointmentResponse(Appointment app) {
        return DoctorAppointmentResponse.builder()
                .id(app.getId())
                .patientName(app.getPatient().getFullName())
                .serviceType(app.getReason())
                .diagnosis(app.getDiagnosis())
                .prescription(app.getPrescription())
                .appointmentDate(app.getAppointmentDate())
                .time(app.getAppointmentTime())
                .status(app.getStatus().name())
                .build();
    }
}
