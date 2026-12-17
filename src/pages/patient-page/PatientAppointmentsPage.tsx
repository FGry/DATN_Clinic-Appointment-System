import React, { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { PatientLayout } from '../../components/layout/PatientLayout';
import { authService } from '../../services/authService';
import { getLocalDateString } from '../../utils/dateUtils';
import {
  type AppointmentPayload,
  type PatientAppointment,
  type PatientDoctor,
  patientAppointmentApi,
} from '../../services/patientAppointmentService';

const statusStyles: Record<string, { label: string; className: string; dot: string }> = {
  PENDING: { label: 'Chờ xác nhận', className: 'text-warning-emphasis', dot: 'bg-warning' },
  CONFIRMED: { label: 'Đã xác nhận', className: 'text-success', dot: 'bg-success' },
  CANCELLED: { label: 'Đã hủy', className: 'text-danger', dot: 'bg-danger' },
  REJECTED: { label: 'Bị từ chối', className: 'text-danger', dot: 'bg-danger' },
  COMPLETED: { label: 'Đã hoàn tất', className: 'text-muted', dot: 'bg-secondary' },
};

const formatDateTime = (appointment: PatientAppointment) => {
  const date = new Date(`${appointment.appointmentDate}T${appointment.appointmentTime}`);
  return new Intl.DateTimeFormat('vi-VN', {
    month: '2-digit',
    day: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
};

const getTodayDateValue = () => getLocalDateString();

const isPastSlot = (appointmentDate: string, slot: string, now: Date = new Date()): boolean => {
  if (!appointmentDate || !slot) {
    return false;
  }

  const today = getLocalDateString(now);
  if (appointmentDate < today) {
    return true;
  }
  if (appointmentDate > today) {
    return false;
  }

  const [hour, minute] = slot.split(':').map(Number);
  if (Number.isNaN(hour) || Number.isNaN(minute)) {
    return false;
  }

  const slotMinutes = hour * 60 + minute;
  const nowMinutes = now.getHours() * 60 + now.getMinutes();
  return slotMinutes <= nowMinutes;
};

const buildSlotsFromSchedules = (schedules: Array<{ startTime: string; endTime: string }>) => {
  const slotSet = new Set<string>();

  schedules.forEach((schedule) => {
    const [startHour, startMinute] = schedule.startTime.split(':').map(Number);
    const [endHour, endMinute] = schedule.endTime.split(':').map(Number);
    if (
      Number.isNaN(startHour) ||
      Number.isNaN(startMinute) ||
      Number.isNaN(endHour) ||
      Number.isNaN(endMinute)
    ) {
      return;
    }

    let currentMinutes = startHour * 60 + startMinute;
    const endMinutes = endHour * 60 + endMinute;

    while (currentMinutes < endMinutes) {
      const hour = Math.floor(currentMinutes / 60);
      const minute = currentMinutes % 60;
      if (hour !== 12) {
        slotSet.add(`${String(hour).padStart(2, '0')}:${String(minute).padStart(2, '0')}`);
      }
      currentMinutes += 30;
    }
  });

  return Array.from(slotSet).sort();
};

export const PatientAppointmentsPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const [showModal, setShowModal] = useState(searchParams.get('openBooking') === '1');
  const [appointments, setAppointments] = useState<PatientAppointment[]>([]);
  const [doctors, setDoctors] = useState<PatientDoctor[]>([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [monthFilter, setMonthFilter] = useState('ALL');
  const [yearFilter, setYearFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const preferredDoctorId = Number(searchParams.get('doctorId') ?? '0');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const [appointmentData, doctorData] = await Promise.all([
        patientAppointmentApi.getAppointments(),
        patientAppointmentApi.getDoctors(),
      ]);
      setAppointments(appointmentData);
      setDoctors(doctorData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tải danh sách lịch khám');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadData();
  }, []);

  useEffect(() => {
    if (searchParams.get('openBooking') === '1') {
      setShowModal(true);
    }
  }, [searchParams]);

  const years = useMemo(
    () => Array.from(new Set(appointments.map((item) => new Date(item.appointmentDate).getFullYear()))),
    [appointments],
  );

  const filteredAppointments = appointments.filter((appointment) => {
    const date = new Date(appointment.appointmentDate);
    const matchesStatus = statusFilter === 'ALL' || appointment.status === statusFilter;
    const matchesMonth = monthFilter === 'ALL' || date.getMonth() + 1 === Number(monthFilter);
    const matchesYear = yearFilter === 'ALL' || date.getFullYear() === Number(yearFilter);
    return matchesStatus && matchesMonth && matchesYear;
  });

  return (
    <PatientLayout>
      <div className="mx-auto font-manrope" style={{ maxWidth: '1200px' }}>
        <div className="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3 mb-5">
          <div>
            <h2 className="fw-bolder mb-1" style={{ color: '#001835' }}>Lịch khám của tôi</h2>
            <p className="text-muted mb-0">Quản lý lịch hẹn và lịch sử khám bệnh với các bác sĩ chuyên khoa.</p>
          </div>
          <button
            className="btn fw-bold px-4 py-2 d-flex align-items-center gap-2 rounded-3 shadow-sm text-white"
            style={{ backgroundColor: '#001835' }}
            onClick={() => {
              setShowModal(true);
              if (searchParams.get('openBooking') === '1') {
                setSearchParams({}, { replace: true });
              }
            }}
          >
            <i className="bi bi-calendar-plus fs-5"></i> Đặt lịch khám mới
          </button>
        </div>

        <div className="card border-0 shadow-sm rounded-4 p-4 mb-4 bg-white">
          <div className="d-flex flex-wrap align-items-end gap-3">
            <div className="d-flex align-items-center gap-2 fw-bold me-2" style={{ color: '#006a6a' }}>
              <i className="bi bi-funnel fs-5"></i>
              <span>Lọc lịch sử</span>
            </div>
            <div>
              <label className="form-label small text-muted fw-bold text-uppercase mb-1">Tháng</label>
              <select className="form-select bg-light border-0 fw-medium" value={monthFilter} onChange={(event) => setMonthFilter(event.target.value)}>
                <option value="ALL">Tất cả các tháng</option>
                {Array.from({ length: 12 }, (_, index) => (
                  <option key={index + 1} value={index + 1}>Tháng {index + 1}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="form-label small text-muted fw-bold text-uppercase mb-1">Năm</label>
              <select className="form-select bg-light border-0 fw-medium" value={yearFilter} onChange={(event) => setYearFilter(event.target.value)}>
                <option value="ALL">Tất cả các năm</option>
                {years.map((year) => <option key={year} value={year}>{year}</option>)}
              </select>
            </div>
            <div>
              <label className="form-label small text-muted fw-bold text-uppercase mb-1">Trạng thái</label>
              <select className="form-select bg-light border-0 fw-medium" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
                <option value="ALL">Tất cả trạng thái</option>
                <option value="PENDING">Chờ xác nhận</option>
                <option value="CONFIRMED">Đã xác nhận</option>
                <option value="COMPLETED">Đã hoàn tất</option>
                <option value="CANCELLED">Đã hủy</option>
              </select>
            </div>
            <button className="btn btn-outline-secondary fw-bold rounded-3 bg-white ms-auto" onClick={() => {
              setStatusFilter('ALL');
              setMonthFilter('ALL');
              setYearFilter('ALL');
            }}>Đặt lại</button>
          </div>
        </div>

        {error && <div className="alert alert-danger border-0 shadow-sm">{error}</div>}

        <div className="card border-0 shadow-sm rounded-4 overflow-hidden bg-white">
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead className="bg-light">
                <tr className="text-uppercase small fw-bold text-muted">
                  <th className="py-3 px-4">Ngày & Giờ</th>
                  <th className="py-3 px-4">Bác sĩ</th>
                  <th className="py-3 px-4">Chuyên khoa</th>
                  <th className="py-3 px-4">Trạng thái</th>
                  <th className="py-3 px-4 text-end">Thao tác</th>
                </tr>
              </thead>
              <tbody className="border-top-0">
                {loading && (
                  <tr><td colSpan={5} className="text-center text-muted py-5">Đang tải danh sách lịch khám...</td></tr>
                )}
                {!loading && filteredAppointments.length === 0 && (
                  <tr><td colSpan={5} className="text-center text-muted py-5">Không tìm thấy lịch khám nào.</td></tr>
                )}
                {!loading && filteredAppointments.map((appointment) => {
                  const style = statusStyles[appointment.status] ?? statusStyles.PENDING;
                  return (
                    <tr key={appointment.id}>
                      <td className="px-4 py-4 fw-bold" style={{ color: '#001835' }}>{formatDateTime(appointment)}</td>
                      <td className="px-4 py-4 fw-bold text-dark">{appointment.doctorName}</td>
                      <td className="px-4 py-4"><span className="badge rounded-pill px-3 py-2 fw-bold" style={{ backgroundColor: '#e6f4f4', color: '#006a6a' }}>{appointment.specialtyName}</span></td>
                      <td className="px-4 py-4">
                        <span className={`d-inline-flex align-items-center gap-2 small fw-bold ${style.className}`}>
                          <span className={`${style.dot} rounded-circle`} style={{ width: '8px', height: '8px' }}></span> {style.label}
                        </span>
                      </td>
                      <td className="px-4 py-4 text-end">
                        <Link to={`/patient/appointments/${appointment.id}`} className="btn btn-sm fw-bold px-3 py-2 rounded-3 text-white shadow-sm" style={{ backgroundColor: '#001835' }}>
                          Xem chi tiết
                        </Link>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>

        {showModal && (
          <BookingModal
            doctors={doctors}
            preferredDoctorId={preferredDoctorId}
            onClose={() => {
              setShowModal(false);
              setSearchParams({}, { replace: true });
            }}
            onSaved={() => {
              setShowModal(false);
              setSearchParams({}, { replace: true });
              void loadData();
            }}
          />
        )}
      </div>
    </PatientLayout>
  );
};

type BookingModalProps = {
  doctors: PatientDoctor[];
  preferredDoctorId?: number;
  onClose: () => void;
  onSaved: () => void;
};

const BookingModal: React.FC<BookingModalProps> = ({ doctors, preferredDoctorId, onClose, onSaved }) => {
  const session = authService.getSession();
  const today = getTodayDateValue();
  const [payload, setPayload] = useState<AppointmentPayload>({
    doctorId: preferredDoctorId ?? doctors[0]?.id ?? 0,
    appointmentDate: today,
    appointmentTime: '',
    reason: '',
  });
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [scheduleLoading, setScheduleLoading] = useState(false);
  const [scheduleError, setScheduleError] = useState('');
  const [availableSlots, setAvailableSlots] = useState<string[]>([]);
  const [bookedSlots, setBookedSlots] = useState<string[]>([]);

  const selectedDoctor = doctors.find((doctor) => doctor.id === payload.doctorId);
  const bookedSlotSet = useMemo(() => new Set(bookedSlots), [bookedSlots]);
  const [now, setNow] = useState(() => new Date());

  useEffect(() => {
    const timer = window.setInterval(() => {
      setNow(new Date());
    }, 30_000);
    return () => window.clearInterval(timer);
  }, []);

  useEffect(() => {
    if (doctors.length === 0) {
      return;
    }

    setPayload((current) => {
      const preferredDoctorExists = Boolean(
        preferredDoctorId && doctors.some((doctor) => doctor.id === preferredDoctorId),
      );
      const nextDoctorId =
        preferredDoctorId && preferredDoctorExists
          ? preferredDoctorId
          : current.doctorId || doctors[0].id;

      return {
        ...current,
        doctorId: nextDoctorId,
        appointmentDate: current.appointmentDate || today,
      };
    });
  }, [doctors, preferredDoctorId, today]);

  useEffect(() => {
    let cancelled = false;

    const loadAvailability = async () => {
      if (!payload.doctorId || !payload.appointmentDate) {
        setAvailableSlots([]);
        setBookedSlots([]);
        return;
      }

      setScheduleLoading(true);
      setScheduleError('');

      try {
        const [scheduleData, appointmentData] = await Promise.all([
          patientAppointmentApi.getDoctorSchedules(payload.doctorId, payload.appointmentDate),
          patientAppointmentApi.getAppointments(),
        ]);

        if (cancelled) {
          return;
        }

        const nextSlots = buildSlotsFromSchedules(scheduleData);

        const nextBookedSlots = appointmentData
          .filter((appointment) => {
            return (
              appointment.doctorId === payload.doctorId &&
              appointment.appointmentDate === payload.appointmentDate &&
              appointment.status !== 'CANCELLED' &&
              appointment.status !== 'REJECTED'
            );
          })
          .map((appointment) => appointment.appointmentTime.slice(0, 5));

        setAvailableSlots(nextSlots);
        setBookedSlots(nextBookedSlots);

        if (
          payload.appointmentTime &&
          (
            !nextSlots.includes(payload.appointmentTime) ||
            nextBookedSlots.includes(payload.appointmentTime) ||
            isPastSlot(payload.appointmentDate, payload.appointmentTime)
          )
        ) {
          setPayload((current) => ({ ...current, appointmentTime: '' }));
        }
      } catch (err) {
        if (!cancelled) {
          setAvailableSlots([]);
          setBookedSlots([]);
          setScheduleError(err instanceof Error ? err.message : 'Không thể tải lịch trống của bác sĩ');
        }
      } finally {
        if (!cancelled) {
          setScheduleLoading(false);
        }
      }
    };

    void loadAvailability();

    return () => {
      cancelled = true;
    };
  }, [payload.doctorId, payload.appointmentDate, payload.appointmentTime, selectedDoctor?.fullName]);

  const handleDoctorChange = (doctorId: number) => {
    setPayload((current) => ({
      ...current,
      doctorId,
      appointmentTime: '',
    }));
  };

  const handleDateChange = (appointmentDate: string) => {
    setPayload((current) => ({
      ...current,
      appointmentDate,
      appointmentTime: '',
    }));
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError('');

    if (!availableSlots.includes(payload.appointmentTime)) {
      setSaving(false);
      setError('Vui lòng chọn khung giờ khám còn trống.');
      return;
    }

    if (bookedSlotSet.has(payload.appointmentTime)) {
      setSaving(false);
      setError('Khung giờ này đã có người đặt. Vui lòng chọn khung giờ khác.');
      return;
    }

    if (isPastSlot(payload.appointmentDate, payload.appointmentTime, new Date())) {
      setSaving(false);
      setError('Khung giờ này đã qua. Vui lòng chọn khung giờ khác.');
      return;
    }

    try {
      await patientAppointmentApi.createAppointment(payload);
      onSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đặt lịch khám');
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <div className="modal-backdrop fade show" style={{ backdropFilter: 'blur(5px)', backgroundColor: 'rgba(0,24,53,0.5)' }}></div>
      <div className="modal fade show d-block" tabIndex={-1}>
        <div className="modal-dialog modal-dialog-centered modal-lg">
          <form className="modal-content border-0 shadow-lg rounded-4 overflow-hidden" onSubmit={handleSubmit}>
            <div className="modal-header bg-white py-4 px-4 border-bottom">
              <h4 className="modal-title fw-bolder" style={{ color: '#001835' }}>Đặt lịch khám mới</h4>
              <button type="button" className="btn-close" onClick={onClose}></button>
            </div>
            <div className="modal-body p-4">
              {error && <div className="alert alert-danger">{error}</div>}
              <div className="mb-3">
                <label className="form-label fw-bold text-muted small">Tên bệnh nhân</label>
                <input className="form-control bg-light" value={session?.username ?? 'Bệnh nhân hiện tại'} disabled />
              </div>
              <div className="row g-3">
                <div className="col-md-6">
                  <label className="form-label fw-bold text-muted small">Chuyên khoa</label>
                  <input className="form-control bg-light" value={selectedDoctor?.specialtyName ?? ''} disabled />
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-bold text-muted small">Bác sĩ mong muốn</label>
                  <select
                    className="form-select"
                    required
                    value={payload.doctorId || ''}
                    onChange={(event) => handleDoctorChange(Number(event.target.value))}
                  >
                    <option value="">Chọn bác sĩ</option>
                    {doctors.map((doctor) => <option key={doctor.id} value={doctor.id}>{doctor.fullName}</option>)}
                  </select>
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-bold text-muted small">Ngày khám</label>
                  <input className="form-control" type="date" min={today} required value={payload.appointmentDate} onChange={(event) => handleDateChange(event.target.value)} />
                </div>
                <div className="col-12">
                  <label className="form-label fw-bold text-muted small">Giờ khám</label>
                  {scheduleLoading ? (
                    <div className="border rounded-3 p-3 text-muted small">Đang tải danh sách ca khám...</div>
                  ) : scheduleError ? (
                    <div className="alert alert-warning mb-0">{scheduleError}</div>
                  ) : availableSlots.length === 0 ? (
                    <div className="border rounded-3 p-3 text-muted small">Bác sĩ này hiện chưa có lịch khám cho ngày hôm nay</div>
                  ) : (
                    <div className="d-flex flex-wrap gap-2">
                      {availableSlots.map((slot) => {
                        const isBooked = bookedSlotSet.has(slot);
                        const isPast = isPastSlot(payload.appointmentDate, slot, now);
                        const isDisabled = isBooked || isPast;
                        const isSelected = payload.appointmentTime === slot && !isDisabled;

                        return (
                          <button
                            key={slot}
                            type="button"
                            className={`btn btn-sm rounded-3 fw-bold px-3 py-2 ${isSelected ? 'text-white' : 'btn-outline-secondary'}`}
                            style={{
                              backgroundColor: isSelected ? '#001835' : undefined,
                              opacity: isDisabled ? 0.35 : 1,
                              textDecoration: isDisabled ? 'line-through' : 'none',
                              cursor: isDisabled ? 'not-allowed' : 'pointer',
                            }}
                            disabled={isDisabled}
                            title={
                              isBooked
                                ? 'Khung giờ đã có người đặt'
                                : isPast
                                  ? 'Khung giờ này đã qua'
                                  : undefined
                            }
                            onClick={() => setPayload((current) => ({ ...current, appointmentTime: slot }))}
                          >
                            {slot}
                          </button>
                        );
                      })}
                    </div>
                  )}
                  {!scheduleLoading && !scheduleError && availableSlots.length > 0 && (
                    <div className="form-text mt-2">
                      {availableSlots.every((slot) => bookedSlotSet.has(slot) || isPastSlot(payload.appointmentDate, slot, now))
                        ? 'Tất cả khung giờ trong ngày này đã quá giờ hoặc đã được đặt. Vui lòng chọn ngày khác.'
                        : 'Các khung giờ gạch ngang là lịch đã có người đặt hoặc đã quá giờ.'}
                    </div>
                  )}
                </div>
                <div className="col-12">
                  <label className="form-label fw-bold text-muted small">Lý do khám</label>
                  <textarea className="form-control" rows={3} placeholder="Vui lòng mô tả triệu chứng hoặc vấn đề sức khỏe của bạn..." value={payload.reason} onChange={(event) => setPayload((current) => ({ ...current, reason: event.target.value }))}></textarea>
                </div>
              </div>
              <div className="bg-success-subtle border-start border-4 border-success p-3 rounded-end-3 d-flex gap-3 mt-4">
                <i className="bi bi-info-circle text-success"></i>
                <small className="text-success-emphasis fw-medium">Vui lòng đến trước 15 phút để hoàn tất thủ tục check-in và đo chỉ số sinh tồn ban đầu.</small>
              </div>
            </div>
            <div className="modal-footer bg-light py-3 px-4 border-top-0">
              <button type="button" className="btn btn-link text-muted fw-bold text-decoration-none px-4" onClick={onClose}>Hủy</button>
              <button type="submit" className="btn text-white fw-bold px-4 rounded-3 shadow-sm" style={{ backgroundColor: '#001835' }} disabled={saving || doctors.length === 0 || !payload.doctorId || !payload.appointmentDate || !payload.appointmentTime || !availableSlots.includes(payload.appointmentTime) || bookedSlotSet.has(payload.appointmentTime) || isPastSlot(payload.appointmentDate, payload.appointmentTime, now) || scheduleLoading}>
                {saving ? 'Đang đặt lịch...' : 'Xác nhận đặt lịch'} <i className="bi bi-arrow-right ms-2"></i>
              </button>
            </div>
          </form>
        </div>
      </div>
    </>
  );
};
