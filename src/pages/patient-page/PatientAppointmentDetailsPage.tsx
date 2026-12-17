import React, { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { PatientLayout } from '../../components/layout/PatientLayout';
import { getLocalDateString } from '../../utils/dateUtils';
import {
  type AppointmentPayload,
  type PatientAppointment,
  type PatientDoctor,
  patientAppointmentApi,
} from '../../services/patientAppointmentService';

const statusLabel: Record<string, string> = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  CANCELLED: 'Đã hủy',
  REJECTED: 'Bị từ chối',
  COMPLETED: 'Đã hoàn tất',
};

const formatDate = (value: string) => new Intl.DateTimeFormat('vi', {
  weekday: 'short',
  month: 'short',
  day: '2-digit',
  year: 'numeric',
}).format(new Date(`${value}T00:00:00`));

const formatTime = (value: string) => new Intl.DateTimeFormat('vi', {
  hour: '2-digit',
  minute: '2-digit',
}).format(new Date(`2024-01-01T${value}`));

export const PatientAppointmentDetailsPage: React.FC = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const appointmentId = Number(id);
  const [appointment, setAppointment] = useState<PatientAppointment | null>(null);
  const [doctors, setDoctors] = useState<PatientDoctor[]>([]);
  const [showReschedule, setShowReschedule] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async () => {
    if (!appointmentId) {
      setError('Thiếu mã lịch khám.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setError('');
    try {
      const [appointmentData, doctorData] = await Promise.all([
        patientAppointmentApi.getAppointment(appointmentId),
        patientAppointmentApi.getDoctors(),
      ]);
      setAppointment(appointmentData);
      setDoctors(doctorData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tải thông tin lịch khám');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadData();
  }, [appointmentId]);

  const handleCancel = async () => {
    if (!appointment || !window.confirm('Hủy lịch khám này?')) {
      return;
    }
    try {
      const updated = await patientAppointmentApi.cancelAppointment(appointment.id);
      setAppointment(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể hủy lịch khám');
    }
  };

  const canModify = appointment && !['CANCELLED', 'COMPLETED', 'REJECTED'].includes(appointment.status);

  return (
    <PatientLayout>
      <div className="mx-auto font-manrope w-100" style={{ maxWidth: '960px' }}>
        <div className="d-flex flex-column flex-sm-row justify-content-between align-items-sm-center gap-2 mb-3 mb-md-4">
          <div>
            <h3 className="fw-bolder mb-1" style={{ color: '#001835' }}>Chi tiết lịch khám</h3>
            <p className="text-muted small mb-0">Xem lại thông tin buổi khám và kết quả khám bệnh của bạn.</p>
          </div>
          <Link to="/patient/appointments" className="btn btn-link fw-bold text-decoration-none d-inline-flex align-items-center gap-2 px-0" style={{ color: '#006a6a' }}>
            <i className="bi bi-arrow-left"></i> Quay lại danh sách
          </Link>
        </div>

        {error && <div className="alert alert-danger border-0 shadow-sm">{error}</div>}
        {loading && <div className="card border-0 shadow-sm rounded-4 p-5 text-center text-muted">Đang tải lịch khám...</div>}

        {!loading && appointment && (
          <div className="card border-0 shadow-sm rounded-4 overflow-hidden position-relative bg-white">
            <div className="card-header bg-white border-bottom p-3 p-md-4 d-flex flex-wrap justify-content-between align-items-center gap-2">
              <div>
                <p className="text-muted fw-bold text-uppercase mb-1" style={{ fontSize: '11px' }}>Mã lịch khám</p>
                <span className="fw-bold" style={{ color: '#001835' }}>#APT-{String(appointment.id).padStart(6, '0')}</span>
              </div>
              <span className="badge rounded-pill px-3 py-2 fw-bold text-success bg-success-subtle d-inline-flex align-items-center gap-2">
                <span className="bg-success rounded-circle" style={{ width: '6px', height: '6px' }}></span> {statusLabel[appointment.status]}
              </span>
            </div>

            <div className="card-body p-3 p-md-4">
              <div className="row g-3">
                <div className="col-md-6">
                  <div className="d-flex gap-3 align-items-start">
                    <div className="bg-light rounded-3 d-flex align-items-center justify-content-center flex-shrink-0" style={{ width: '48px', height: '48px' }}>
                      <i className="bi bi-briefcase-medical fs-4" style={{ color: '#001835' }}></i>
                    </div>
                    <div>
                      <p className="text-muted small fw-bold mb-0">Bác sĩ phụ trách</p>
                      <h5 className="fw-bold mb-1" style={{ color: '#001835' }}>{appointment.doctorName}</h5>
                      <span className="badge rounded-pill" style={{ backgroundColor: '#e6f4f4', color: '#006a6a' }}>{appointment.specialtyName}</span>
                    </div>
                  </div>
                </div>
                <div className="col-md-6">
                  <div className="d-flex gap-3 align-items-start">
                    <div className="bg-light rounded-3 d-flex align-items-center justify-content-center flex-shrink-0" style={{ width: '48px', height: '48px' }}>
                      <i className="bi bi-calendar-event fs-4" style={{ color: '#001835' }}></i>
                    </div>
                    <div>
                      <p className="text-muted small fw-bold mb-0">Ngày & Giờ</p>
                      <h5 className="fw-bold mb-1" style={{ color: '#001835' }}>{formatTime(appointment.appointmentTime)}</h5>
                      <p className="mb-0 text-muted small">{formatDate(appointment.appointmentDate)}</p>
                    </div>
                  </div>
                </div>
                <div className="col-12">
                  <div className="bg-light p-3 rounded-3">
                    <p className="text-muted fw-bold small mb-1">Lý do khám</p>
                    <p className="fw-medium text-dark mb-0">{appointment.reason || 'Không có lý do được cung cấp.'}</p>
                  </div>
                </div>
                {(appointment.status === 'COMPLETED' || appointment.diagnosis || appointment.prescription) && (
                  <>
                    <div className="col-md-6">
                      <div className="p-3 rounded-3 h-100 border" style={{ backgroundColor: '#f8fafc' }}>
                        <p className="fw-bold small mb-1 text-uppercase" style={{ color: '#001835', fontSize: '11px' }}>
                          <i className="bi bi-clipboard2-pulse me-1" style={{ color: '#006a6a' }}></i>Chẩn đoán của bác sĩ
                        </p>
                        <p className={`mb-0 small ${appointment.diagnosis ? 'fw-medium text-dark' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                          {appointment.diagnosis || 'Chưa có chẩn đoán.'}
                        </p>
                      </div>
                    </div>
                    <div className="col-md-6">
                      <div className="p-3 rounded-3 h-100 border" style={{ backgroundColor: '#f0fdf9', borderColor: '#bae6fd' }}>
                        <p className="fw-bold small mb-1 text-uppercase" style={{ color: '#001835', fontSize: '11px' }}>
                          <i className="bi bi-capsule me-1" style={{ color: '#006a6a' }}></i>Đơn thuốc
                        </p>
                        <p className={`mb-0 small ${appointment.prescription ? 'fw-medium text-dark' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                          {appointment.prescription || 'Chưa có đơn thuốc.'}
                        </p>
                      </div>
                    </div>
                  </>
                )}
                <div className="col-12">
                  <div className="bg-warning-subtle border-start border-4 border-warning rounded-end-3 p-3 d-flex gap-3">
                    <i className="bi bi-info-circle-fill text-warning fs-5"></i>
                    <div>
                      <h6 className="fw-bold text-dark mb-1 small">Thông báo từ phòng khám</h6>
                      <p className="text-dark opacity-75 mb-0 small">
                        {appointment.status === 'COMPLETED'
                          ? 'Bạn có thể mang đơn thuốc này ra quầy lễ tân để được hỗ trợ mua thuốc.'
                          : 'Vui lòng đến trước 15 phút để hoàn tất thủ tục check-in và đo các chỉ số sinh tồn ban đầu.'}
                      </p>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <div className="card-footer bg-light bg-opacity-50 border-top p-3 p-md-4 d-flex flex-wrap gap-2 justify-content-end">
              <button className="btn btn-outline-danger fw-bold px-4 rounded-3 bg-white" disabled={!canModify} onClick={handleCancel}>
                Hủy lịch khám
              </button>
              <button className="btn text-white fw-bold px-4 rounded-3 shadow-sm" style={{ backgroundColor: '#001835' }} disabled={!canModify} onClick={() => setShowReschedule(true)}>
                Đặt lại lịch
              </button>
            </div>
          </div>
        )}

        {!loading && !appointment && (
          <button className="btn btn-link fw-bold" onClick={() => navigate('/patient/appointments')}>Quay lại danh sách lịch khám</button>
        )}

        {showReschedule && appointment && (
          <RescheduleModal
            appointment={appointment}
            doctors={doctors}
            onClose={() => setShowReschedule(false)}
            onSaved={(updated) => {
              setAppointment(updated);
              setShowReschedule(false);
            }}
          />
        )}
      </div>
    </PatientLayout>
  );
};

type RescheduleModalProps = {
  appointment: PatientAppointment;
  doctors: PatientDoctor[];
  onClose: () => void;
  onSaved: (appointment: PatientAppointment) => void;
};

const RescheduleModal: React.FC<RescheduleModalProps> = ({ appointment, doctors, onClose, onSaved }) => {
  const today = getLocalDateString();
  const [payload, setPayload] = useState<AppointmentPayload>({
    doctorId: appointment.doctorId,
    appointmentDate: appointment.appointmentDate,
    appointmentTime: appointment.appointmentTime.slice(0, 5),
    reason: appointment.reason ?? '',
  });
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError('');

    const now = new Date();
    const currentDate = getLocalDateString(now);
    const [hour, minute] = payload.appointmentTime.split(':').map(Number);
    const slotMinutes = hour * 60 + minute;
    const nowMinutes = now.getHours() * 60 + now.getMinutes();

    if (
      payload.appointmentDate < currentDate ||
      (payload.appointmentDate === currentDate && !Number.isNaN(slotMinutes) && slotMinutes <= nowMinutes)
    ) {
      setSaving(false);
      setError('Không thể đặt lại lịch cho thời gian đã qua.');
      return;
    }

    try {
      const updated = await patientAppointmentApi.rescheduleAppointment(appointment.id, payload);
      onSaved(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể đặt lại lịch khám');
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <div className="modal-backdrop fade show" style={{ backgroundColor: 'rgba(0,24,53,0.5)' }}></div>
      <div className="modal fade show d-block" tabIndex={-1}>
        <div className="modal-dialog modal-dialog-centered">
          <form className="modal-content border-0 shadow-lg rounded-4" onSubmit={handleSubmit}>
            <div className="modal-header">
              <h5 className="modal-title fw-bold" style={{ color: '#001835' }}>Đặt lại lịch khám</h5>
              <button type="button" className="btn-close" onClick={onClose}></button>
            </div>
            <div className="modal-body">
              {error && <div className="alert alert-danger">{error}</div>}
              <div className="row g-3">
                <div className="col-12">
                  <label className="form-label fw-bold text-muted small">Bác sĩ</label>
                  <select className="form-select" value={payload.doctorId} onChange={(event) => setPayload((current) => ({ ...current, doctorId: Number(event.target.value) }))}>
                    {doctors.map((doctor) => <option key={doctor.id} value={doctor.id}>{doctor.fullName} - {doctor.specialtyName}</option>)}
                  </select>
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-bold text-muted small">Ngày</label>
                  <input className="form-control" type="date" min={today} required value={payload.appointmentDate} onChange={(event) => setPayload((current) => ({ ...current, appointmentDate: event.target.value }))} />
                </div>
                <div className="col-md-6">
                  <label className="form-label fw-bold text-muted small">Giờ</label>
                  <input className="form-control" type="time" required value={payload.appointmentTime} onChange={(event) => setPayload((current) => ({ ...current, appointmentTime: event.target.value }))} />
                </div>
                <div className="col-12">
                  <label className="form-label fw-bold text-muted small">Lý do</label>
                  <textarea className="form-control" rows={3} value={payload.reason} onChange={(event) => setPayload((current) => ({ ...current, reason: event.target.value }))}></textarea>
                </div>
              </div>
            </div>
            <div className="modal-footer bg-light border-0">
              <button type="button" className="btn btn-link text-muted fw-bold text-decoration-none" onClick={onClose}>Hủy</button>
              <button type="submit" className="btn text-white fw-bold" style={{ backgroundColor: '#001835' }} disabled={saving}>
                {saving ? 'Đang lưu...' : 'Lưu thay đổi'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </>
  );
};
