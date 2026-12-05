import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { LogoutButton } from '../common/LogoutButton';

interface DoctorLayoutProps {
  children: React.ReactNode;
}

export const DoctorLayout: React.FC<DoctorLayoutProps> = ({ children }) => {
  const location = useLocation();
  const [isSidebarOpen, setIsSidebarOpen] = useState(false);

  const isActive = (path: string) => {
    return location.pathname === path || (location.pathname.startsWith(`${path}/`) && path !== '/doctor')
      ? "bg-st-secondary text-white shadow-sm fw-bold" 
      : "text-white-50 hover-sidebar-link fw-medium";
  };

  const isDashboardActive = location.pathname === '/doctor' 
      ? "bg-st-secondary text-white shadow-sm fw-bold" 
      : "text-white-50 hover-sidebar-link fw-medium";

  return (
    <div className="bg-light min-vh-100 font-manrope overflow-x-hidden">
      {isSidebarOpen && (
        <div
          className="position-fixed top-0 start-0 w-100 h-100 d-lg-none"
          style={{ zIndex: 1045, backgroundColor: 'rgba(0,24,53,0.6)', backdropFilter: 'blur(4px)' }}
          onClick={() => setIsSidebarOpen(false)}
        ></div>
      )}

      <aside
        className="border-end-0 position-fixed top-0 start-0 vh-100 d-flex flex-column shadow-sm doctor-sidebar"
        style={{
          width: '280px',
          zIndex: 1050,
          backgroundColor: '#001835',
          transform: isSidebarOpen ? 'translateX(0)' : 'translateX(-100%)',
          transition: 'transform 0.3s cubic-bezier(0.4, 0, 0.2, 1)',
        }}
      >
        <div className="p-3 pt-3 mb-4 border-bottom d-flex align-items-center justify-content-between" style={{ borderColor: 'rgba(255,255,255,0.1)' }}>
          <div className="text-start">
            <h5 className="mb-0 fw-bold tracking-tight text-white">Phòng khám Minh Ngọc</h5>
            <small className="fw-bold text-uppercase" style={{ color: '#6fd7d6', fontSize: '10px', letterSpacing: '1px' }}>Cổng thông tin bác sĩ</small>
          </div>
          <button className="btn d-lg-none text-white-50 p-0" onClick={() => setIsSidebarOpen(false)}>
            <i className="bi bi-x-lg fs-5"></i>
          </button>
        </div>
        
        <nav className="nav flex-column flex-grow-1 px-3 gap-2">
          <Link to="/doctor" onClick={() => setIsSidebarOpen(false)} className={`nav-link rounded-3 d-flex align-items-center gap-3 px-3 py-3 transition-all ${isDashboardActive}`}>
            <i className="bi bi-grid-1x2-fill fs-5"></i> Tổng quan
          </Link>
          <Link to="/doctor/patients" onClick={() => setIsSidebarOpen(false)} className={`nav-link rounded-3 d-flex align-items-center gap-3 px-3 py-3 transition-all ${isActive('/doctor/patients')}`}>
            <i className="bi bi-people-fill fs-5"></i> Bệnh nhân hôm nay
          </Link>
          <Link to="/doctor/schedule" onClick={() => setIsSidebarOpen(false)} className={`nav-link rounded-3 d-flex align-items-center gap-3 px-3 py-3 transition-all ${isActive('/doctor/schedule')}`}>
            <i className="bi bi-calendar-week-fill fs-5"></i> Lịch làm việc
          </Link>
        </nav>

        <div className="p-4 border-top mt-auto" style={{ borderColor: 'rgba(255,255,255,0.1)' }}>
           <div className="d-flex align-items-center gap-3 px-2">
              <i className="bi bi-shield-check-fill fs-5" style={{ color: '#6fd7d6' }}></i>
              <div className="lh-1">
                <p className="fw-bold text-uppercase mb-1 text-white-50" style={{ fontSize: '9px', letterSpacing: '0.5px' }}>Tuân thủ HIPAA</p>
                <p className="small mb-0 text-white opacity-50" style={{ fontSize: '10px' }}>Truy cập lâm sàng an toàn</p>
              </div>
           </div>
        </div>
      </aside>

      <div className="flex-grow-1 d-flex flex-column doctor-main-wrapper" style={{ minWidth: 0 }}>
        <header className="bg-white border-bottom position-sticky top-0 d-flex justify-content-between align-items-center px-3 px-md-4 py-3 shadow-sm" style={{ zIndex: 1030 }}>
          <button className="btn btn-light d-lg-none rounded-3 p-2" onClick={() => setIsSidebarOpen(true)}>
            <i className="bi bi-list fs-4"></i>
          </button>

          <div className="d-flex align-items-center gap-3 gap-md-4 ms-auto">
            <button className="btn btn-light rounded-circle p-0 d-flex position-relative align-items-center justify-content-center shadow-sm" style={{ width: '42px', height: '42px' }}>
              <i className="bi bi-bell-fill text-muted fs-5"></i>
            </button>
            <div className="border-start d-none d-sm-block" style={{ height: '30px' }}></div>
            <div className="d-flex align-items-center gap-3 ps-2">
              <div className="text-end d-none d-md-block">
                <p className="mb-0 fw-bold lh-1 text-dark" style={{ color: '#001835' }}>Bác sĩ</p>
                <small className="fw-bold" style={{ color: '#006a6a', fontSize: '11px', textTransform: 'uppercase' }}>Phòng khám</small>
              </div>
              <img src="https://placehold.co/100x100" alt="Hồ sơ" className="rounded-circle border border-2 border-white shadow-sm" style={{ width: '44px', height: '44px', objectFit: 'cover' }} />
              <LogoutButton className="ms-2 transition-all active-scale" />
            </div>
          </div>
        </header>

        <main className="p-3 p-md-4 flex-grow-1 bg-light bg-opacity-50">
          {children}
        </main>
      </div>
      
      <style>{`
        .doctor-main-wrapper { margin-left: 0; transition: margin 0.3s ease; }
        @media (min-width: 992px) {
          .doctor-sidebar { transform: translateX(0) !important; }
          .doctor-main-wrapper { margin-left: 280px; }
        }
        .bg-st-primary { background-color: #001835 !important; }
        .bg-st-secondary { background-color: #006a6a !important; }
        .text-st-primary { color: #001835 !important; }
        .hover-sidebar-link:hover { background-color: rgba(255, 255, 255, 0.1); color: #ffffff !important; }
        .focus-ring-teal:focus { box-shadow: 0 0 0 0.25rem rgba(0, 106, 106, 0.1) !important; background-color: #fff !important; border: 1px solid #006a6a !important; }
      `}</style>
    </div>
  );
};
