import React, { useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { InputField } from '../../components/common/InputField';
import { Button } from '../../components/common/Button';
import { AuthSidePanel } from '../../components/auth/AuthSidePanel';
import { authService } from '../../services/authService';

export const VerifyOtpPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const email = (location.state as any)?.email || 'email của bạn';
  const [otp, setOtp] = useState('');
  const [error, setError] = useState('');
  const [isLoading, setIsLoading] = useState(false);

  const handleVerifyOtp = (e: React.FormEvent) => {
    e.preventDefault();
    if (otp.length < 4) { setError('Mã OTP không hợp lệ.'); return; }
    setIsLoading(true);
    authService.verifyOtp({ email, otp: otp.trim() })
      .then(() => navigate('/reset-password', { state: { email } }))
      .catch((err) => setError(err?.message || 'Mã OTP không đúng.'))
      .finally(() => setIsLoading(false));
  };

  return (
    <div className="container-fluid p-0 min-vh-100 d-flex font-manrope">
      <div className="row g-0 w-100">
        <AuthSidePanel
          imageAlt="Xác minh"
          title={
            <>
              XÁC MINH
              <br />
              DANH TÍNH CỦA BẠN.
            </>
          }
        />

        <div className="col-12 col-lg-6 d-flex align-items-center justify-content-center p-3 p-sm-4 p-lg-5 flex-grow-1" style={{ backgroundColor: '#f2f3fc' }}>
          <main className="w-100" style={{ maxWidth: '430px' }}>
            <div className="card border-0 shadow-lg rounded-4 p-4 bg-white text-center">
              <div className="bg-light d-inline-flex p-3 rounded-circle mb-3 mx-auto">
                <span className="material-symbols-outlined fs-1" style={{ color: '#001835' }}>verified_user</span>
              </div>
              <h2 className="fw-bold mb-2" style={{ color: '#001835' }}>Xác minh Email</h2>
              <p className="text-muted small">Chúng tôi đã gửi mã đến <strong>{email}</strong></p>
              <form onSubmit={handleVerifyOtp} className="mt-4">
                <InputField id="otp" label="" type="text" placeholder="000000" className="text-center fs-4 tracking-widest fw-bold" maxLength={6} value={otp} onChange={(e) => setOtp(e.target.value)} required />
                {error && <div className="alert alert-danger py-2 small fw-bold mt-2">{error}</div>}
                <Button type="submit" fullWidth className="mt-4 shadow-sm" disabled={isLoading}>
                  {isLoading ? 'Đang xác minh...' : 'Xác minh & Tiếp tục'}
                </Button>
              </form>
            </div>
          </main>
        </div>
      </div>
    </div>
  );
};