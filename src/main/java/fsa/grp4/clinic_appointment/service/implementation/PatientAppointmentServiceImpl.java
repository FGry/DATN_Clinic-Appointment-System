package fsa.grp4.clinic_appointment.service.implementation;

import fsa.grp4.clinic_appointment.dto.appointment.AppointmentRequest;
import fsa.grp4.clinic_appointment.dto.appointment.AppointmentResponse;
import fsa.grp4.clinic_appointment.dto.doctor.AdminDoctorResponse;
import fsa.grp4.clinic_appointment.dto.doctor.DoctorScheduleResponse;
import fsa.grp4.clinic_appointment.dto.specialty.SpecialtyResponse;
import fsa.grp4.clinic_appointment.entity.Appointment;
import fsa.grp4.clinic_appointment.entity.AppointmentStatus;
import fsa.grp4.clinic_appointment.entity.Doctor;
import fsa.grp4.clinic_appointment.entity.DoctorSchedule;
import fsa.grp4.clinic_appointment.entity.User;
import fsa.grp4.clinic_appointment.exception.ConflictException;
import fsa.grp4.clinic_appointment.exception.NotFoundException;
import fsa.grp4.clinic_appointment.mapper.AdminDoctorMapper;
import fsa.grp4.clinic_appointment.mapper.SpecialtyMapper;
import fsa.grp4.clinic_appointment.repository.contract.IAppointmentRepository;
import fsa.grp4.clinic_appointment.repository.contract.IDoctorRepository;
import fsa.grp4.clinic_appointment.repository.contract.ISpecialtyRepository;
import fsa.grp4.clinic_appointment.repository.contract.IUserRepository;
import fsa.grp4.clinic_appointment.security.utils.SecurityConstants;
import fsa.grp4.clinic_appointment.service.contract.IPatientAppointmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PatientAppointmentServiceImpl implements IPatientAppointmentService {

    private final IAppointmentRepository appointmentRepository;
    private final IDoctorRepository doctorRepository;
    private final IUserRepository userRepository;
    private final ISpecialtyRepository specialtyRepository;
    private final AdminDoctorMapper adminDoctorMapper;
    private final SpecialtyMapper specialtyMapper;

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getMyAppointments() {
        User patient = getAuthenticatedPatient();
        return appointmentRepository.findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(patient.getId())
                .stream()
                .map(this::mapToAppointmentResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse getMyAppointment(int appointmentId) {
        return mapToAppointmentResponse(getOwnedAppointment(appointmentId));
    }

    @Override
    @Transactional
    public AppointmentResponse createMyAppointment(AppointmentRequest request) {
        validateDoctorSchedule(request.getDoctorId(), request.getAppointmentDate(), request.getAppointmentTime());

        if (appointmentRepository.existsActiveSlot(
                request.getDoctorId(), request.getAppointmentDate(), request.getAppointmentTime())) {
            throw new ConflictException("Khung giờ này đã được đặt. Vui lòng chọn thời gian khác.");
        }

        User patient = getAuthenticatedPatient();
        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bác sĩ"));

        Appointment appointment = Appointment.builder()
                .patient(patient)
                .doctor(doctor)
                .appointmentDate(request.getAppointmentDate())
                .appointmentTime(request.getAppointmentTime())
                .reason(request.getReason())
                .status(AppointmentStatus.PENDING)
                .build();

        return mapToAppointmentResponse(appointmentRepository.save(appointment));
    }

    @Override
    @Transactional
    public AppointmentResponse rescheduleMyAppointment(int appointmentId, AppointmentRequest request) {
        Appointment appointment = getOwnedAppointment(appointmentId);
        if (appointment.getStatus() == AppointmentStatus.CANCELLED || appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("Lịch khám này không thể đặt lại.");
        }
        validateDoctorSchedule(request.getDoctorId(), request.getAppointmentDate(), request.getAppointmentTime());
        if (appointmentRepository.existsActiveSlotForAnotherAppointment(
                appointmentId, request.getDoctorId(), request.getAppointmentDate(), request.getAppointmentTime())) {
            throw new ConflictException("Khung giờ này đã được đặt. Vui lòng chọn thời gian khác.");
        }

        Doctor doctor = doctorRepository.findById(request.getDoctorId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bác sĩ"));

        appointment.setDoctor(doctor);
        appointment.setAppointmentDate(request.getAppointmentDate());
        appointment.setAppointmentTime(request.getAppointmentTime());
        appointment.setReason(request.getReason());
        appointment.setStatus(AppointmentStatus.PENDING);

        return mapToAppointmentResponse(appointmentRepository.save(appointment));
    }

    @Override
    @Transactional
    public AppointmentResponse cancelMyAppointment(int appointmentId) {
        Appointment appointment = getOwnedAppointment(appointmentId);
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new ConflictException("Lịch khám đã hoàn thành, không thể hủy.");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        return mapToAppointmentResponse(appointmentRepository.save(appointment));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminDoctorResponse> getAvailableDoctors() {
        return doctorRepository.findAll()
                .stream()
                .map(adminDoctorMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> getDoctorSchedules(int doctorId, LocalDate date) {
        List<DoctorSchedule> schedules = date != null
                ? doctorRepository.findScheduleByDoctorIdAndDate(doctorId, date).map(List::of).orElseGet(List::of)
                : doctorRepository.findSchedulesByDoctorId(doctorId);

        return schedules.stream()
                .filter(schedule -> !Boolean.FALSE.equals(schedule.getIsActive()))
                .map(schedule -> DoctorScheduleResponse.builder()
                        .id(schedule.getId())
                        .doctorId(schedule.getDoctor().getId())
                        .doctorName(schedule.getDoctor().getUser().getFullName())
                        .date(schedule.getDate())
                        .startTime(schedule.getStartTime())
                        .endTime(schedule.getEndTime())
                        .build())
                .toList();
    }

    private void validateDoctorSchedule(int doctorId, LocalDate date, LocalTime time) {
        validateNotPastDateTime(date, time, LocalDate.now(), LocalTime.now());

        DoctorSchedule schedule = doctorRepository.findScheduleByDoctorIdAndDate(doctorId, date)
                .filter(s -> !Boolean.FALSE.equals(s.getIsActive()))
                .orElseThrow(() -> new ConflictException("Bác sĩ này hiện chưa có lịch khám cho ngày hôm nay"));

        if (time.isBefore(schedule.getStartTime()) || !time.isBefore(schedule.getEndTime())) {
            throw new ConflictException("Khung giờ đã chọn nằm ngoài lịch làm việc của bác sĩ.");
        }
    }

    void validateNotPastDateTime(LocalDate date, LocalTime time, LocalDate today, LocalTime now) {
        if (date.isBefore(today)) {
            throw new ConflictException("Không thể đặt lịch khám cho ngày trong quá khứ.");
        }
        if (date.equals(today) && !time.isAfter(now)) {
            throw new ConflictException("Khung giờ này đã qua. Vui lòng chọn khung giờ khác.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SpecialtyResponse> getSpecialties() {
        return specialtyMapper.toResponses(specialtyRepository.getAll());
    }

    private Appointment getOwnedAppointment(int appointmentId) {
        User patient = getAuthenticatedPatient();
        Appointment appointment = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lịch khám"));

        if (appointment.getPatient().getId() != patient.getId()) {
            throw new NotFoundException("Không tìm thấy lịch khám");
        }
        return appointment;
    }

    private User getAuthenticatedPatient() {
        String username = SecurityConstants.getAuthenticatedUsername();
        return userRepository.getByUsername(username)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy bệnh nhân"));
    }

    private AppointmentResponse mapToAppointmentResponse(Appointment appointment) {
        return AppointmentResponse.builder()
                .id(appointment.getId())
                .patientId(appointment.getPatient().getId())
                .doctorId(appointment.getDoctor().getId())
                .patientName(appointment.getPatient().getFullName())
                .doctorName(appointment.getDoctor().getUser().getFullName())
                .specialtyName(appointment.getDoctor().getSpecialty().getName())
                .appointmentDate(appointment.getAppointmentDate())
                .appointmentTime(appointment.getAppointmentTime())
                .reason(appointment.getReason())
                .diagnosis(appointment.getDiagnosis())
                .prescription(appointment.getPrescription())
                .status(appointment.getStatus())
                .build();
    }
}
