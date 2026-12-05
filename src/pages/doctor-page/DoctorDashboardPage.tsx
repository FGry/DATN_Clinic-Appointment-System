import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { DoctorLayout } from '../../components/layout/DoctorLayout';
import { authService } from '../../services/authService';
import { doctorService, type DoctorAppointmentResponse, type DoctorDashboardStats } from '../../services/doctorService';
import { ToastNotification, type ToastType } from '../../components/common/ToastNotification';
import { formatDisplayDate, getLocalDateString } from '../../utils/dateUtils';

export const DoctorDashboardPage: React.FC = () => {
  const session = authService.getSession();
  const [doctorId, setDoctorId] = useState(0);

  const [stats, setStats] = useState<DoctorDashboardStats>({
    todaysAppointments: 0,
    pendingReviews: 0,
    totalPatients: 0,
    completedToday: 0,
  });
  const [schedule, setSchedule] = useState<DoctorAppointmentResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState<{ show: boolean; message: string; type: ToastType }>({
    show: false,
    message: '',
    type: 'success',
  });

  useEffect(() => {
    const loadDoctor = async () => {
      try {
        const currentDoctor = await doctorService.getCurrentDoctor();
        setDoctorId(currentDoctor.doctorId);
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Không thể xác định hồ sơ bác sĩ';
        setError(message);
        setLoading(false);
        setToast({ show: true, message, type: 'error' });
      }
    };

    void loadDoctor();
  }, []);

  useEffect(() => {
    const loadDashboard = async () => {
      if (!doctorId) {
        return;
      }

      try {
        setLoading(true);
        const [statsData, scheduleData] = await Promise.all([
          doctorService.getDashboardStats(doctorId),
          doctorService.getSchedule(doctorId, { all: true }),
        ]);
        const todayStr = getLocalDateString();
        const upcoming = scheduleData.filter(
          (item) =>
            (!item.appointmentDate || item.appointmentDate >= todayStr) &&
            item.status !== 'CANCELLED' &&
            item.status !== 'REJECTED',
        );
        setStats(statsData);
        setSchedule(upcoming);
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Không thể tải tổng quan bác sĩ';
        setError(message);
        setToast({ show: true, message, type: 'error' });
      } finally {
        setLoading(false);
      }
    };

    void loadDashboard();
  }, [doctorId]);

  const formatTime = (time: string) => {
    const [hourText, minute] = time.split(':');
    const hour = Number(hourText);
    if (Number.isNaN(hour)) return time;

    const suffix = hour >= 12 ? 'CH' : 'SA';
    const displayHour = hour % 12 || 12;
    return `${String(displayHour).padStart(2, '0')}:${minute} ${suffix}`;
  };

  return (
    <DoctorLayout>
      <ToastNotification
        show={toast.show}
        message={toast.message}
        type={toast.type}
        onClose={() => setToast((prev) => ({ ...prev, show: false }))}
      />
      <div className="mx-auto font-manrope" style={{ maxWidth: '1400px' }}>
        {/* Phần chào mừng */}
        <section className="mb-5">
          <h2 className="fw-bolder mb-1" style={{ color: '#001835' }}>Chào mừng trở lại, {session?.username ?? 'Bác sĩ'}!</h2>
          <p className="text-muted fs-6 mb-0">Dưới đây là tổng quan nhanh về tình trạng phòng khám hôm nay.</p>
        </section>

        {error && <div className="alert alert-danger border-0 shadow-sm">{error}</div>}

        {/* Bố cục thẻ tóm tắt Bento */}
        <section className="row g-4 mb-5">
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 h-100 bg-white" style={{ borderLeft: '4px solid #001835' }}>
              <div className="d-flex justify-content-between align-items-start mb-4">
                <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-calendar-check-fill fs-4" style={{ color: '#001835' }}></i>
                </div>
                <span className="badge bg-success-subtle text-success rounded-pill px-3 py-2 fw-bold">Dữ liệu trực tiếp</span>
              </div>
              <p className="text-muted fw-bold text-uppercase mb-1" style={{ fontSize: '11px', letterSpacing: '1px' }}>Lịch khám hôm nay</p>
              <h1 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{loading ? '...' : stats.todaysAppointments}</h1>
            </div>
          </div>
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 h-100 bg-white" style={{ borderLeft: '4px solid #006a6a' }}>
              <div className="d-flex justify-content-between align-items-start mb-4">
                <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-clipboard2-pulse-fill fs-4" style={{ color: '#006a6a' }}></i>
                </div>
                <span className="badge bg-danger-subtle text-danger rounded-pill px-3 py-2 fw-bold">Chờ duyệt</span>
              </div>
              <p className="text-muted fw-bold text-uppercase mb-1" style={{ fontSize: '11px', letterSpacing: '1px' }}>Chờ xem xét</p>
              <h1 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{loading ? '...' : stats.pendingReviews}</h1>
            </div>
          </div>
          <div className="col-md-4">
            <div className="card shadow-sm rounded-4 p-4 h-100 bg-white" style={{ borderLeft: '4px solid #455f87' }}>
              <div className="d-flex justify-content-between align-items-start mb-4">
                <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '50px', height: '50px' }}>
                  <i className="bi bi-people-fill fs-4" style={{ color: '#455f87' }}></i>
                </div>
                <span className="badge bg-light text-muted border rounded-pill px-3 py-2 fw-bold">Hoạt động tháng này</span>
              </div>
              <p className="text-muted fw-bold text-uppercase mb-1" style={{ fontSize: '11px', letterSpacing: '1px' }}>Tổng bệnh nhân</p>
              <h1 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{loading ? '...' : stats.totalPatients}</h1>
            </div>
          </div>
        </section>

        <div className="row g-4">
          {/* Bảng hoạt động bệnh nhân gần đây */}
          <div className="col-md-8">
            <div className="card border-0 shadow-sm rounded-4 overflow-hidden h-100 bg-white">
              <div className="card-header bg-white border-bottom p-4 d-flex justify-content-between align-items-center">
                <h5 className="mb-0 fw-bold font-manrope" style={{ color: '#001835' }}>Hoạt động bệnh nhân gần đây</h5>
                <Link to="/doctor/schedule" className="btn btn-link fw-bold text-decoration-none p-0" style={{ color: '#006a6a' }}>Xem tất cả</Link>
              </div>
              <div className="table-responsive">
                <table className="table table-hover align-middle mb-0">
                  <thead className="bg-light">
                    <tr>
                      <th className="py-3 px-4 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '1px' }}>Tên</th>
                      <th className="py-3 px-4 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '1px' }}>Giờ</th>
                      <th className="py-3 px-4 text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '1px' }}>Trạng thái</th>
                      <th className="py-3 px-4 text-end text-muted text-uppercase fw-bold" style={{ fontSize: '11px', letterSpacing: '1px' }}>Hành động</th>
                    </tr>
                  </thead>
                  <tbody className="border-top-0">
                    {schedule.slice(0, 4).map((item) => (
                      <tr key={item.id}>
                        <td className="px-4 py-4">
                          <div className="d-flex align-items-center gap-3">
                            <div className="rounded-circle d-flex align-items-center justify-content-center fw-bold text-white shadow-sm" style={{ width: '40px', height: '40px', backgroundColor: '#001835' }}>
                              {item.patientName.split(' ').map((part) => part[0]).join('').slice(0, 2).toUpperCase()}
                            </div>
                            <span className="fw-bold" style={{ color: '#001835' }}>{item.patientName}</span>
                          </div>
                        </td>
                        <td className="px-4 py-4 text-muted small fw-medium">
                          {item.appointmentDate ? `${formatDisplayDate(item.appointmentDate)} · ` : ''}
                          {formatTime(item.time)}
                        </td>
                        <td className="px-4 py-4"><span className="badge rounded-pill px-3 py-2 fw-bold" style={{ backgroundColor: item.status === 'COMPLETED' ? '#e6f4f4' : '#f0f0f9', color: item.status === 'COMPLETED' ? '#006a6a' : '#001835' }}>{item.status}</span></td>
                        <td className="px-4 py-4 text-end"><Link to="/doctor/schedule" className="btn btn-link text-muted p-0"><i className="bi bi-three-dots-vertical"></i></Link></td>
                      </tr>
                    ))}
                    {schedule.length === 0 && !loading && <tr><td className="text-center text-muted py-5" colSpan={4}>Chưa có lịch khám nào.</td></tr>}
                  </tbody>
                </table>
              </div>
            </div>
          </div>

          {/* Lịch làm việc sắp tới */}
          <div className="col-md-4">
            <div className="card border-0 shadow-sm rounded-4 p-4 h-100 bg-white">
              <h5 className="mb-4 fw-bold font-manrope" style={{ color: '#001835' }}>Lịch làm việc sắp tới</h5>
              <div className="d-flex flex-column gap-3">
                {schedule.slice(0, 2).map((item) => (
                  <div key={item.id} className="d-flex align-items-start gap-3 p-3 bg-light rounded-3 border hover-bg-white transition-all cursor-pointer">
                    <div className="text-center bg-white shadow-sm rounded-2 py-2 px-3" style={{ minWidth: '60px' }}>
                      <p className="fw-bold mb-0" style={{ color: '#001835' }}>{formatTime(item.time).split(' ')[0]}</p>
                      <small className="text-muted fw-bold" style={{ fontSize: '10px' }}>{formatTime(item.time).split(' ')[1]}</small>
                    </div>
                    <div className="grow">
                      <p className="fw-bold mb-1" style={{ color: '#001835' }}>{item.serviceType || 'Khám tổng quát'}</p>
                      <small className="text-muted d-block"><i className="bi bi-person me-1"></i>{item.patientName}</small>
                      {item.appointmentDate && (
                        <small className="text-muted d-block"><i className="bi bi-calendar3 me-1"></i>{formatDisplayDate(item.appointmentDate)}</small>
                      )}
                    </div>
                    <i className="bi bi-chevron-right text-muted mt-2"></i>
                  </div>
                ))}
                {schedule.length === 0 && !loading && <div className="text-muted">Không có lịch làm việc sắp tới.</div>}
              </div>
            </div>
          </div>
        </div>
      </div>
    </DoctorLayout>
  );
};
