import React from 'react';
import { useNavigate } from 'react-router-dom';
import type { AiDoctorCard as AiDoctorCardType } from '../../services/aiTriageService';
import { authService } from '../../services/authService';

interface AiDoctorCardProps {
  doctor: AiDoctorCardType;
}

export const AiDoctorCard: React.FC<AiDoctorCardProps> = ({ doctor }) => {
  const navigate = useNavigate();
  const session = authService.getSession();

  const handleBook = () => {
    if (session?.role === 'ROLE_PATIENT') {
      navigate(`/patient/appointments?doctorId=${doctor.doctorId}&openBooking=1`);
    } else {
      navigate('/login');
    }
  };

  const formatFee = (fee: number) => {
    return fee > 0 ? fee.toLocaleString('vi-VN') + ' đ' : 'Liên hệ';
  };

  const formatDate = (dateStr: string) => {
    const date = new Date(dateStr);
    return date.toLocaleDateString('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' });
  };

  return (
    <div className="card border-0 shadow-sm mb-2" style={{ borderRadius: '12px', overflow: 'hidden' }}>
      <div className="card-body p-3">
        <div className="d-flex align-items-center gap-2 mb-2">
          {/* Avatar */}
          <img
            src={doctor.avaUrl || `https://ui-avatars.com/api/?name=${encodeURIComponent(doctor.fullName)}&background=006a6a&color=fff&size=48`}
            alt={doctor.fullName}
            className="rounded-circle flex-shrink-0"
            style={{ width: '48px', height: '48px', objectFit: 'cover' }}
            onError={(e) => {
              (e.target as HTMLImageElement).src = `https://ui-avatars.com/api/?name=${encodeURIComponent(doctor.fullName)}&background=006a6a&color=fff&size=48`;
            }}
          />
          {/* Info */}
          <div className="flex-grow-1 min-w-0">
            <div className="fw-semibold text-truncate" style={{ color: 'var(--st-primary)', fontSize: '0.875rem' }}>
              {doctor.fullName}
            </div>
            <div className="text-truncate" style={{ color: 'var(--st-secondary)', fontSize: '0.75rem' }}>
              <i className="bi bi-hospital me-1"></i>{doctor.specialtyName}
            </div>
          </div>
          {/* Fee */}
          <div className="flex-shrink-0 text-end">
            <div className="badge" style={{ backgroundColor: 'rgba(0,106,106,0.1)', color: 'var(--st-secondary)', fontSize: '0.7rem' }}>
              {formatFee(doctor.fee)}
            </div>
          </div>
        </div>

        {/* Experience */}
        {doctor.experience && (
          <div className="mb-2" style={{ fontSize: '0.75rem', color: '#6c757d' }}>
            <i className="bi bi-award me-1"></i>{doctor.experience}
          </div>
        )}

        {/* Available Slots */}
        {doctor.availableSlots && doctor.availableSlots.length > 0 && (
          <div className="mb-2">
            <div style={{ fontSize: '0.7rem', color: '#6c757d', marginBottom: '4px' }}>
              <i className="bi bi-calendar3 me-1"></i>Lịch trống gần nhất:
            </div>
            <div className="d-flex flex-wrap gap-1">
              {doctor.availableSlots.map((slot, idx) => (
                <span
                  key={idx}
                  className="badge"
                  style={{ backgroundColor: 'rgba(0,106,106,0.08)', color: 'var(--st-secondary)', fontSize: '0.65rem', fontWeight: 500 }}
                >
                  {formatDate(slot.date)} {slot.startTime}–{slot.endTime}
                </span>
              ))}
            </div>
          </div>
        )}

        {/* Book Button */}
        <button
          className="btn btn-st-secondary w-100 py-1"
          style={{ fontSize: '0.8rem', borderRadius: '8px' }}
          onClick={handleBook}
        >
          <i className="bi bi-calendar-check me-1"></i>
          {session?.role === 'ROLE_PATIENT' ? 'Đặt lịch ngay' : 'Đăng nhập để đặt lịch'}
        </button>
      </div>
    </div>
  );
};
