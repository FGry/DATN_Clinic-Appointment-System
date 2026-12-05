import React, { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { PatientLayout } from '../../components/layout/PatientLayout';
import { authService } from '../../services/authService';
import {
  type PatientAppointment,
  type PatientDoctor,
  patientAppointmentApi,
} from '../../services/patientAppointmentService';

const formatAppointmentDate = (appointment: PatientAppointment) =>
  new Intl.DateTimeFormat('vi-VN', {
    month: '2-digit',
    day: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(`${appointment.appointmentDate}T${appointment.appointmentTime}`));

const statusLabelMap: Record<string, string> = {
  PENDING: 'Chờ xác nhận',
  CONFIRMED: 'Đã xác nhận',
  CANCELLED: 'Đã hủy',
  REJECTED: 'Bị từ chối',
  COMPLETED: 'Đã hoàn tất',
};

const initials = (name: string) => name.split(' ').map((part) => part[0]).join('').slice(0, 2).toUpperCase();

export const PatientDashboardPage: React.FC = () => {
  const session = authService.getSession();
  const [appointments, setAppointments] = useState<PatientAppointment[]>([]);
  const [doctors, setDoctors] = useState<PatientDoctor[]>([]);
  const [search, setSearch] = useState('');
  const [specialty, setSpecialty] = useState('ALL');
  const [error, setError] = useState('');

  useEffect(() => {
    const loadDashboard = async () => {
      try {
        const [appointmentData, doctorData] = await Promise.all([
          patientAppointmentApi.getAppointments(),
          patientAppointmentApi.getDoctors(),
        ]);
        setAppointments(appointmentData);
        setDoctors(doctorData);
      } catch (err) {
        setError(err instanceof Error ? err.message : 'Không thể tải trang tổng quan');
      }
    };

    void loadDashboard();
  }, []);

  const upcomingAppointments = appointments
    .filter((appointment) => ['PENDING', 'CONFIRMED'].includes(appointment.status))
    .slice(0, 3);

  const specialties = useMemo(() => Array.from(new Set(doctors.map((doctor) => doctor.specialtyName))), [doctors]);
  const filteredDoctors = doctors.filter((doctor) => {
    const matchesSearch = doctor.fullName.toLowerCase().includes(search.toLowerCase());
    const matchesSpecialty = specialty === 'ALL' || doctor.specialtyName === specialty;
    return matchesSearch && matchesSpecialty;
  }).slice(0, 3);

  return (
    <PatientLayout>
      <div className="mx-auto font-manrope" style={{ maxWidth: '1400px' }}>
        <section className="mb-5">
          <h2 className="fw-bolder mb-2" style={{ color: '#001835' }}>Chào mừng trở lại, {session?.username ?? 'Bệnh nhân'}!</h2>
          <p className="text-muted fs-6">Bạn hiện có {upcomingAppointments.length} lịch khám đang hoạt động.</p>
        </section>

        {error && <div className="alert alert-danger border-0 shadow-sm">{error}</div>}

        <section className="mb-5">
          <div className="d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3 mb-4">
            <h3 className="fw-bolder m-0" style={{ color: '#001835' }}>Tìm bác sĩ</h3>
            <div className="d-flex gap-3">
              <div className="input-group shadow-sm rounded-pill overflow-hidden border bg-white" style={{ width: '250px' }}>
                <span className="input-group-text bg-white border-0"><i className="bi bi-search text-muted"></i></span>
                <input type="text" className="form-control border-0 bg-white shadow-none" placeholder="Tên bác sĩ..." value={search} onChange={(event) => setSearch(event.target.value)} />
              </div>
              <select className="form-select shadow-sm rounded-pill border bg-white text-muted fw-medium" style={{ width: '200px' }} value={specialty} onChange={(event) => setSpecialty(event.target.value)}>
                <option value="ALL">Tất cả chuyên khoa</option>
                {specialties.map((item) => <option key={item} value={item}>{item}</option>)}
              </select>
            </div>
          </div>

          <div className="row g-4">
            {filteredDoctors.map((doctor) => (
              <div className="col-md-4" key={doctor.id}>
                <div className="card border-0 shadow-sm rounded-4 p-4 h-100 bg-white">
                  <div className="d-flex align-items-center gap-3 mb-3">
                    <div className="rounded-circle d-flex align-items-center justify-content-center fw-bold text-white shadow-sm" style={{ width: '48px', height: '48px', backgroundColor: '#001835' }}>
                      {initials(doctor.fullName)}
                    </div>
                    <div>
                      <h6 className="fw-bold mb-1" style={{ color: '#001835' }}>{doctor.fullName}</h6>
                      <small className="fw-bold" style={{ color: '#006a6a' }}>{doctor.specialtyName}</small>
                    </div>
                  </div>
                  <p className="text-muted small flex-grow-1">{doctor.experience || 'Sẵn sàng tiếp nhận tư vấn và khám bệnh.'}</p>
                  <Link to={`/patient/appointments?doctorId=${doctor.id}&openBooking=1`} className="btn text-white fw-bold rounded-3" style={{ backgroundColor: '#001835' }}>
                    Đặt lịch khám
                  </Link>
                </div>
              </div>
            ))}
            {filteredDoctors.length === 0 && <div className="col-12 text-muted">Không tìm thấy bác sĩ phù hợp.</div>}
          </div>
        </section>

        <section>
          <div className="d-flex justify-content-between align-items-center mb-4">
            <h3 className="fw-bolder m-0" style={{ color: '#001835' }}>Lịch khám gần đây</h3>
            <Link to="/patient/appointments" className="btn btn-link text-decoration-none fw-bold p-0" style={{ color: '#006a6a' }}>Xem tất cả</Link>
          </div>

          <div className="card border-0 shadow-sm rounded-4 overflow-hidden bg-white">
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
                {appointments.slice(0, 3).map((appointment) => (
                  <tr key={appointment.id}>
                    <td className="px-4 py-4 fw-bold" style={{ color: '#001835' }}>{formatAppointmentDate(appointment)}</td>
                    <td className="px-4 py-4 fw-bold text-dark">{appointment.doctorName}</td>
                    <td className="px-4 py-4"><span className="badge rounded-pill px-3 py-2 fw-bold" style={{ backgroundColor: '#e6f4f4', color: '#006a6a' }}>{appointment.specialtyName}</span></td>
                    <td className="px-4 py-4 small fw-bold text-muted">{statusLabelMap[appointment.status] ?? appointment.status}</td>
                    <td className="px-4 py-4 text-end"><Link to={`/patient/appointments/${appointment.id}`} className="btn btn-link text-muted p-0"><i className="bi bi-three-dots-vertical fs-5"></i></Link></td>
                  </tr>
                ))}
                {appointments.length === 0 && <tr><td className="text-center text-muted py-5" colSpan={5}>Chưa có lịch khám nào.</td></tr>}
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </PatientLayout>
  );
};
