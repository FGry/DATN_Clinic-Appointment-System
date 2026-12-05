import React, { useEffect, useMemo, useState } from 'react';
import { ToastNotification, type ToastType } from '../../components/common/ToastNotification';
import { DoctorLayout } from '../../components/layout/DoctorLayout';
import { doctorService, type DoctorAppointmentResponse, type DoctorAppointmentStatus } from '../../services/doctorService';
import { formatDisplayDate, getLocalDateString, parseLocalDate } from '../../utils/dateUtils';

export const DoctorSchedulePage: React.FC = () => {
  const [doctorId, setDoctorId] = useState(0);
  const [doctorReady, setDoctorReady] = useState(false);

  const [appointments, setAppointments] = useState<DoctorAppointmentResponse[]>([]);
  const [selectedDate, setSelectedDate] = useState<string>('');
  const [loading, setLoading] = useState(true);
  const [rowSaving, setRowSaving] = useState<Record<number, boolean>>({});
  const [diagnosisDrafts, setDiagnosisDrafts] = useState<Record<number, string>>({});
  const [prescriptionDrafts, setPrescriptionDrafts] = useState<Record<number, string>>({});
  const [showModal, setShowModal] = useState(false);
  const [modalAppointmentId, setModalAppointmentId] = useState<number | null>(null);
  const [modalDiagnosis, setModalDiagnosis] = useState('');
  const [modalPrescription, setModalPrescription] = useState('');
  const [now, setNow] = useState(() => new Date());
  const [toast, setToast] = useState<{ show: boolean; message: string; type: ToastType }>({
    show: false,
    message: '',
    type: 'success',
  });

  useEffect(() => {
    const timer = window.setInterval(() => {
      setNow(new Date());
    }, 30000);
    return () => window.clearInterval(timer);
  }, []);

  const isAppointmentTimeReached = (item: DoctorAppointmentResponse) => {
    const dateStr = item.appointmentDate || getLocalDateString(now);
    const normalizedTime = item.time.length === 5 ? `${item.time}:00` : item.time;
    const scheduledAt = new Date(`${dateStr}T${normalizedTime}`);
    if (Number.isNaN(scheduledAt.getTime())) return true;
    return now.getTime() >= scheduledAt.getTime();
  };

  const statusLabelMap: Record<DoctorAppointmentStatus, string> = {
    PENDING: 'Chờ xác nhận',
    CONFIRMED: 'Đã xác nhận',
    COMPLETED: 'Đã hoàn tất',
    CANCELLED: 'Đã hủy',
    REJECTED: 'Đã từ chối',
  };

  const showToast = (message: string, type: ToastType = 'success') => {
    setToast({ show: true, message, type });
  };

  const handleModalConfirm = async () => {
    const appointmentId = modalAppointmentId;
    if (!appointmentId) return;

    const appointment = appointments.find((a) => a.id === appointmentId);
    if (appointment?.status === 'COMPLETED') {
      showToast('Lịch hẹn đã hoàn tất, không thể thay đổi nữa.', 'error');
      setShowModal(false);
      return;
    }

    if (appointment && !isAppointmentTimeReached(appointment)) {
      showToast('Chưa đến giờ khám, chưa thể hoàn tất lịch hẹn.', 'error');
      return;
    }

    if (!modalDiagnosis.trim()) {
      showToast('Vui lòng nhập chẩn đoán trước khi hoàn tất.', 'error');
      return;
    }

    if (!modalPrescription.trim()) {
      showToast('Vui lòng nhập đơn thuốc trước khi hoàn tất.', 'error');
      return;
    }

    try {
      setRowSaving((prev) => ({ ...prev, [appointmentId]: true }));
      const updated = await doctorService.updateAppointmentStatus(doctorId, appointmentId, {
        status: 'COMPLETED',
        diagnosis: modalDiagnosis,
        prescription: modalPrescription,
      });

      setAppointments((prev) => prev.map((item) => (item.id === appointmentId ? updated : item)));
      setDiagnosisDrafts((prev) => ({ ...prev, [appointmentId]: updated.diagnosis ?? '' }));
      setPrescriptionDrafts((prev) => ({ ...prev, [appointmentId]: updated.prescription ?? '' }));
      showToast('Cập nhật lịch hẹn thành công.', 'success');
      setShowModal(false);
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Cập nhật lịch hẹn thất bại.';
      showToast(message, 'error');
    } finally {
      setRowSaving((prev) => ({ ...prev, [appointmentId]: false }));
    }
  };

  const formatTime = (time: string) => {
    const [hourText, minute] = time.split(':');
    const hour = Number(hourText);
    if (Number.isNaN(hour)) {
      return time;
    }

    const suffix = hour >= 12 ? 'CH' : 'SA';
    const displayHour = hour % 12 || 12;
    return `${String(displayHour).padStart(2, '0')}:${minute} ${suffix}`;
  };

  const fetchSchedule = async () => {
    if (!doctorReady) {
      return;
    }

    if (!doctorId) {
      setAppointments([]);
      setLoading(false);
      return;
    }

    try {
      setLoading(true);
      const data = await doctorService.getSchedule(
        doctorId,
        selectedDate ? { date: selectedDate } : { all: true },
      );
      setAppointments(data);

      const nextDiagnosis: Record<number, string> = {};
      const nextPrescription: Record<number, string> = {};
      data.forEach((item) => {
        nextDiagnosis[item.id] = item.diagnosis ?? '';
        nextPrescription[item.id] = item.prescription ?? '';
      });
      setDiagnosisDrafts(nextDiagnosis);
      setPrescriptionDrafts(nextPrescription);
    } catch (error) {
      console.error('Không tải được lịch khám bác sĩ', error);
      showToast('Không tải được lịch khám.', 'error');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const loadDoctor = async () => {
      try {
        const currentDoctor = await doctorService.getCurrentDoctor();
        setDoctorId(currentDoctor.doctorId);
        setDoctorReady(true);
      } catch (error) {
        console.error('Không thể xác định hồ sơ bác sĩ', error);
        showToast('Không xác định được hồ sơ bác sĩ.', 'error');
        setDoctorReady(true);
        setLoading(false);
      }
    };

    void loadDoctor();
  }, []);

  useEffect(() => {
    fetchSchedule();
  }, [doctorId, doctorReady, selectedDate]);

  

  const completedCount = useMemo(
    () => appointments.filter((item) => item.status === 'COMPLETED').length,
    [appointments],
  );

  const remainingCount = Math.max(appointments.length - completedCount, 0);

  const statusBadgeStyle = (status: DoctorAppointmentStatus): { bg: string; text: string } => {
    switch (status) {
      case 'COMPLETED':
        return { bg: '#e6f4f4', text: '#006a6a' };
      case 'CONFIRMED':
        return { bg: '#f0f0f9', text: '#001835' };
      case 'REJECTED':
      case 'CANCELLED':
        return { bg: '#fdebec', text: '#8f1d2c' };
      default:
        return { bg: '#f5f5f5', text: '#4b5563' };
    }
  };

  return (
    <DoctorLayout>
      <ToastNotification
        show={toast.show}
        message={toast.message}
        type={toast.type}
        onClose={() => setToast((prev) => ({ ...prev, show: false }))}
      />
      <div className="mx-auto font-manrope w-100" style={{ maxWidth: '1320px' }}>
        {/* Tiêu đề ngày & bộ lọc */}
        <section className="d-flex flex-column flex-lg-row align-items-lg-center justify-content-between gap-3 bg-white p-3 p-md-4 rounded-4 shadow-sm border-0 mb-4">
          <div>
            <h3 className="fw-bolder font-manrope mb-2 mb-md-3" style={{ color: '#001835' }}>Lịch làm việc của bác sĩ</h3>
            <div className="d-flex flex-wrap align-items-center gap-2 gap-md-3">
              <div className="d-flex align-items-center gap-2 bg-light px-3 py-2 rounded-3">
                <i className="bi bi-calendar-event fs-5" style={{ color: '#006a6a' }}></i>
                <span className="fw-bolder fs-6 fs-md-5" style={{ color: '#001835' }}>
                  {selectedDate
                    ? parseLocalDate(selectedDate).toLocaleDateString('vi-VN', {
                        year: 'numeric',
                        month: 'long',
                        day: 'numeric',
                      })
                    : 'Tất cả lịch khám'}
                </span>
              </div>
              <div className="d-flex flex-wrap align-items-center gap-2">
                <input
                  type="date"
                  className="form-control form-control-sm"
                  style={{ width: 'auto' }}
                  value={selectedDate}
                  onChange={(e) => setSelectedDate(e.target.value)}
                  aria-label="Chọn ngày khám"
                />
                <button
                  type="button"
                  className="btn btn-sm btn-outline-secondary fw-semibold text-nowrap"
                  onClick={() => setSelectedDate(getLocalDateString())}
                >
                  Hôm nay
                </button>
                {selectedDate && (
                  <button
                    type="button"
                    className="btn btn-sm btn-light border fw-semibold text-nowrap"
                    onClick={() => setSelectedDate('')}
                  >
                    Tất cả
                  </button>
                )}
              </div>
            </div>
          </div>
          {!doctorId && <span className="text-danger fw-semibold">Không tìm thấy phiên đăng nhập bác sĩ.</span>}
        </section>

        {/* Phần danh sách lịch khám (Desktop table + Mobile cards) */}
        <section className="card border-0 shadow-sm rounded-4 overflow-hidden mb-4 bg-white">
          {/* Desktop / Tablet Table */}
          <div className="table-responsive d-none d-md-block">
            <table className="table table-hover align-middle mb-0">
              <thead className="bg-light">
                <tr>
                  <th className="px-3 py-3 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '0.8px', width: '130px' }}>Ngày & Giờ</th>
                  <th className="px-3 py-3 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '0.8px', width: '180px' }}>Bệnh nhân</th>
                  <th className="px-3 py-3 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '0.8px' }}>Chẩn đoán & Đơn thuốc</th>
                  <th className="px-3 py-3 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '0.8px', width: '150px' }}>Trạng thái</th>
                  <th className="px-3 py-3 text-end text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '0.8px', width: '140px' }}>Hành động</th>
                </tr>
              </thead>
              <tbody className="border-top-0">
                {loading && (
                  <tr>
                    <td colSpan={5} className="px-4 py-5 text-center text-muted">
                      <div className="spinner-border text-secondary me-2" role="status"></div>
                      Đang tải lịch khám...
                    </td>
                  </tr>
                )}

                {!loading && appointments.length === 0 && (
                  <tr>
                    <td colSpan={5} className="px-4 py-5 text-center text-muted fw-semibold">
                      {selectedDate ? 'Chưa có lịch hẹn trong ngày đã chọn.' : 'Chưa có lịch hẹn nào.'}
                    </td>
                  </tr>
                )}

                {!loading &&
                  appointments.map((item) => {
                    const badgeStyle = statusBadgeStyle(item.status);
                    const timeReached = isAppointmentTimeReached(item);
                    const isClosed = item.status === 'COMPLETED' || item.status === 'CANCELLED' || item.status === 'REJECTED';
                    const canComplete = !isClosed && timeReached && !rowSaving[item.id];
                    const diagnosisText = (diagnosisDrafts[item.id] ?? '').trim();
                    const prescriptionText = (prescriptionDrafts[item.id] ?? '').trim();

                    return (
                      <tr key={item.id}>
                        <td className="px-3 py-3">
                          <div className="d-flex flex-column gap-1">
                            <div className="d-flex align-items-center gap-1">
                              <i className="bi bi-clock-fill" style={{ color: '#006a6a' }}></i>
                              <span className="fw-bolder" style={{ color: '#001835' }}>{formatTime(item.time)}</span>
                            </div>
                            {item.appointmentDate && (
                              <small className="text-muted fw-semibold">
                                <i className="bi bi-calendar3 me-1"></i>
                                {formatDisplayDate(item.appointmentDate)}
                              </small>
                            )}
                          </div>
                        </td>
                        <td className="px-3 py-3">
                          <div className="d-flex flex-column gap-1">
                            <span className="fw-bold text-dark">{item.patientName}</span>
                            <span className="badge bg-light text-muted border rounded-pill px-2 py-1 fw-semibold" style={{ width: 'fit-content', fontSize: '11px' }}>
                              {item.serviceType || 'Khám bệnh'}
                            </span>
                          </div>
                        </td>
                        <td className="px-3 py-3">
                          <div className="d-flex flex-column gap-2">
                            <div className="rounded-3 px-3 py-2 border" style={{ backgroundColor: '#f8fafc' }}>
                              <div className="fw-bold text-uppercase mb-1" style={{ fontSize: '10px', letterSpacing: '0.5px', color: '#001835' }}>
                                <i className="bi bi-clipboard2-pulse me-1" style={{ color: '#006a6a' }}></i>Chẩn đoán
                              </div>
                              <div className={`small ${diagnosisText ? 'text-dark fw-medium' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                                {diagnosisText || 'Chưa có chẩn đoán'}
                              </div>
                            </div>
                            <div className="rounded-3 px-3 py-2 border" style={{ backgroundColor: '#f8fafc' }}>
                              <div className="fw-bold text-uppercase mb-1" style={{ fontSize: '10px', letterSpacing: '0.5px', color: '#001835' }}>
                                <i className="bi bi-capsule me-1" style={{ color: '#006a6a' }}></i>Đơn thuốc
                              </div>
                              <div className={`small ${prescriptionText ? 'text-dark fw-medium' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                                {prescriptionText || 'Chưa kê đơn thuốc'}
                              </div>
                            </div>
                          </div>
                        </td>
                        <td className="px-3 py-3">
                          <div className="d-flex flex-column gap-1">
                            <span
                              className="badge rounded-pill px-3 py-2 fw-bold"
                              style={{
                                backgroundColor: badgeStyle.bg,
                                color: badgeStyle.text,
                                width: 'fit-content',
                              }}
                            >
                              {statusLabelMap[item.status] ?? item.status}
                            </span>
                            {!isClosed && !timeReached && (
                              <small className="text-warning-emphasis fw-medium" style={{ fontSize: '11px' }}>
                                <i className="bi bi-hourglass-split me-1"></i>Chưa đến giờ khám
                              </small>
                            )}
                          </div>
                        </td>
                        <td className="px-3 py-3 text-end">
                          <button
                            className="btn btn-sm fw-bold text-white px-3 py-2 rounded-3"
                            style={{ backgroundColor: canComplete ? '#006a6a' : '#94a3b8' }}
                            disabled={!canComplete}
                            title={!timeReached && !isClosed ? 'Chỉ có thể hoàn thành khi đến giờ khám hoặc sau giờ khám' : undefined}
                            onClick={() => {
                              setModalAppointmentId(item.id);
                              setModalDiagnosis(diagnosisDrafts[item.id] ?? '');
                              setModalPrescription(prescriptionDrafts[item.id] ?? '');
                              setShowModal(true);
                            }}
                          >
                            {rowSaving[item.id]
                              ? 'Đang lưu...'
                              : item.status === 'COMPLETED'
                                ? 'Đã hoàn tất'
                                : 'Hoàn thành'}
                          </button>
                        </td>
                      </tr>
                    );
                  })}
              </tbody>
            </table>
          </div>

          {/* Mobile Cards */}
          <div className="d-md-none p-3 d-flex flex-column gap-3">
            {loading && (
              <div className="py-4 text-center text-muted">
                <div className="spinner-border text-secondary me-2" role="status"></div>
                Đang tải lịch khám...
              </div>
            )}

            {!loading && appointments.length === 0 && (
              <div className="py-4 text-center text-muted fw-semibold">
                {selectedDate ? 'Chưa có lịch hẹn trong ngày đã chọn.' : 'Chưa có lịch hẹn nào.'}
              </div>
            )}

            {!loading &&
              appointments.map((item) => {
                const badgeStyle = statusBadgeStyle(item.status);
                const timeReached = isAppointmentTimeReached(item);
                const isClosed = item.status === 'COMPLETED' || item.status === 'CANCELLED' || item.status === 'REJECTED';
                const canComplete = !isClosed && timeReached && !rowSaving[item.id];
                const diagnosisText = (diagnosisDrafts[item.id] ?? '').trim();
                const prescriptionText = (prescriptionDrafts[item.id] ?? '').trim();

                return (
                  <div key={item.id} className="border rounded-4 p-3 bg-white shadow-sm d-flex flex-column gap-3">
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <div>
                        <div className="fw-bold text-dark fs-6">{item.patientName}</div>
                        <div className="small text-muted fw-semibold mt-1">
                          <i className="bi bi-clock-fill me-1" style={{ color: '#006a6a' }}></i>
                          {formatTime(item.time)}
                          {item.appointmentDate ? ` · ${formatDisplayDate(item.appointmentDate)}` : ''}
                        </div>
                      </div>
                      <span
                        className="badge rounded-pill px-3 py-2 fw-bold"
                        style={{ backgroundColor: badgeStyle.bg, color: badgeStyle.text }}
                      >
                        {statusLabelMap[item.status] ?? item.status}
                      </span>
                    </div>

                    <div className="d-flex flex-column gap-2">
                      <div className="rounded-3 px-3 py-2 border" style={{ backgroundColor: '#f8fafc' }}>
                        <div className="fw-bold text-uppercase mb-1" style={{ fontSize: '10px', color: '#001835' }}>Chẩn đoán</div>
                        <div className={`small ${diagnosisText ? 'text-dark fw-medium' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                          {diagnosisText || 'Chưa có chẩn đoán'}
                        </div>
                      </div>
                      <div className="rounded-3 px-3 py-2 border" style={{ backgroundColor: '#f8fafc' }}>
                        <div className="fw-bold text-uppercase mb-1" style={{ fontSize: '10px', color: '#001835' }}>Đơn thuốc</div>
                        <div className={`small ${prescriptionText ? 'text-dark fw-medium' : 'text-muted fst-italic'}`} style={{ whiteSpace: 'pre-line' }}>
                          {prescriptionText || 'Chưa kê đơn thuốc'}
                        </div>
                      </div>
                    </div>

                    <div className="d-flex justify-content-between align-items-center pt-1">
                      {!isClosed && !timeReached ? (
                        <small className="text-warning-emphasis fw-medium">
                          <i className="bi bi-hourglass-split me-1"></i>Chưa đến giờ khám
                        </small>
                      ) : (
                        <span className="small text-muted">{item.serviceType || 'Khám bệnh'}</span>
                      )}
                      <button
                        className="btn btn-sm fw-bold text-white px-3 py-2 rounded-3"
                        style={{ backgroundColor: canComplete ? '#006a6a' : '#94a3b8' }}
                        disabled={!canComplete}
                        onClick={() => {
                          setModalAppointmentId(item.id);
                          setModalDiagnosis(diagnosisDrafts[item.id] ?? '');
                          setModalPrescription(prescriptionDrafts[item.id] ?? '');
                          setShowModal(true);
                        }}
                      >
                        {rowSaving[item.id]
                          ? 'Đang lưu...'
                          : item.status === 'COMPLETED'
                            ? 'Đã hoàn tất'
                            : 'Hoàn thành'}
                      </button>
                    </div>
                  </div>
                );
              })}
          </div>

          {/* Modal chẩn đoán & đơn thuốc */}
          {showModal && (
            <>
              <div className="modal-backdrop show" style={{ position: 'fixed', inset: 0, zIndex: 1050 }} />
              <div className="modal show d-block" tabIndex={-1} role="dialog" style={{ zIndex: 1060 }}>
                <div className="modal-dialog modal-dialog-centered modal-lg" role="document">
                  <div className="modal-content border-0 shadow-lg rounded-4 overflow-hidden">
                    <div className="modal-header bg-light border-bottom px-4 py-3">
                      <div>
                        <h5 className="modal-title fw-bolder mb-0" style={{ color: '#001835' }}>Hoàn tất lịch khám</h5>
                        {(() => {
                          const target = appointments.find((a) => a.id === modalAppointmentId);
                          if (!target) return null;
                          return (
                            <small className="text-muted fw-medium">
                              Bệnh nhân: <strong className="text-dark">{target.patientName}</strong> · {formatTime(target.time)}
                              {target.appointmentDate ? ` (${formatDisplayDate(target.appointmentDate)})` : ''}
                            </small>
                          );
                        })()}
                      </div>
                      <button type="button" className="btn-close" aria-label="Đóng" onClick={() => setShowModal(false)}></button>
                    </div>
                    <div className="modal-body p-4">
                      <div className="row g-3">
                        <div className="col-md-6">
                          <label className="form-label fw-bold small text-uppercase" style={{ color: '#001835' }}>
                            <i className="bi bi-clipboard2-pulse me-1" style={{ color: '#006a6a' }}></i>Chẩn đoán
                          </label>
                          <textarea
                            className="form-control bg-light border-0 rounded-3 p-3"
                            rows={6}
                            value={modalDiagnosis}
                            onChange={(e) => setModalDiagnosis(e.target.value)}
                            placeholder="Nhập kết quả chẩn đoán bệnh..."
                          />
                        </div>
                        <div className="col-md-6">
                          <label className="form-label fw-bold small text-uppercase" style={{ color: '#001835' }}>
                            <i className="bi bi-capsule me-1" style={{ color: '#006a6a' }}></i>Đơn thuốc
                          </label>
                          <textarea
                            className="form-control bg-light border-0 rounded-3 p-3"
                            rows={6}
                            value={modalPrescription}
                            onChange={(e) => setModalPrescription(e.target.value)}
                            placeholder="Nhập đơn thuốc (tên thuốc, liều lượng, cách dùng)..."
                          />
                        </div>
                      </div>
                    </div>
                    <div className="modal-footer bg-light border-top px-4 py-3">
                      <button type="button" className="btn btn-light border fw-semibold px-4" onClick={() => setShowModal(false)}>Hủy</button>
                      <button type="button" className="btn fw-bold text-white px-4" style={{ backgroundColor: '#006a6a' }} onClick={handleModalConfirm}>Xác nhận hoàn thành</button>
                    </div>
                  </div>
                </div>
              </div>
            </>
          )}
        </section>

        {/* Thống kê nhanh */}
        <section className="row g-4">
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 d-flex flex-row align-items-center gap-4 bg-white border-start border-4" style={{ borderColor: '#001835' }}>
              <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '56px', height: '56px' }}>
                <i className="bi bi-people-fill fs-3" style={{ color: '#001835' }}></i>
              </div>
              <div>
                <p className="text-muted fw-bold mb-1 text-uppercase" style={{ fontSize: '11px', letterSpacing: '1px' }}>Còn lại</p>
                <h3 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{remainingCount} Bệnh nhân</h3>
              </div>
            </div>
          </div>
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 d-flex flex-row align-items-center gap-4 bg-white border-start border-4" style={{ borderColor: '#006a6a' }}>
              <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '56px', height: '56px' }}>
                <i className="bi bi-check-circle-fill fs-3" style={{ color: '#006a6a' }}></i>
              </div>
              <div>
                <p className="text-muted fw-bold mb-1 text-uppercase" style={{ fontSize: '11px', letterSpacing: '1px' }}>Đã hoàn tất</p>
                <h3 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{completedCount} Ca</h3>
              </div>
            </div>
          </div>
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 d-flex flex-row align-items-center gap-4 bg-white border-start border-4" style={{ borderColor: '#455f87' }}>
              <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '56px', height: '56px' }}>
                <i className="bi bi-stopwatch-fill fs-3" style={{ color: '#455f87' }}></i>
              </div>
              <div>
                <p className="text-muted fw-bold mb-1 text-uppercase" style={{ fontSize: '11px', letterSpacing: '1px' }}>Thời gian TB</p>
                <h3 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>15 phút</h3>
              </div>
            </div>
          </div>
        </section>
      </div>
    </DoctorLayout>
  );
};
