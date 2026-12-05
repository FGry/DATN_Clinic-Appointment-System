import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { InputField } from '../../components/common/InputField';
import { Button } from '../../components/common/Button';
import { AuthSidePanel } from '../../components/auth/AuthSidePanel';
import { authService } from '../../services/authService';

export const ForgotPasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState('');

  const handleVerify = (e: React.FormEvent) => {
    e.preventDefault();
    setIsLoading(true);
    setError('');
    authService.forgotPassword(email)
      .then(() => navigate('/verify-otp', { state: { email } }))
      .catch((err) => setError(err?.message ?? 'Gửi email thất bại'))
      .finally(() => setIsLoading(false));
  };

  return (
    <div className="container-fluid p-0 min-vh-100 d-flex font-manrope">
      <div className="row g-0 w-100">
        <AuthSidePanel
          imageAlt="Quên mật khẩu"
          title={
            <>
              KHÔI PHỤC
              <br />
              TÀI KHOẢN AN TOÀN.
            </>
          }
        />

        <div className="col-12 col-lg-6 d-flex align-items-center justify-content-center p-3 p-sm-4 p-lg-5 flex-grow-1" style={{ backgroundColor: '#f2f3fc' }}>
          <main className="w-100" style={{ maxWidth: '430px' }}>
            <div className="card border-0 shadow-lg rounded-4 p-4 bg-white text-center">
              <div className="bg-light d-inline-flex p-3 rounded-circle mb-3 mx-auto">
                <span className="material-symbols-outlined fs-1" style={{ color: '#001835' }}>lock_reset</span>
              </div>
              <h2 className="fw-bold mb-2" style={{ color: '#001835' }}>Quên mật khẩu</h2>
              <p className="text-muted small mb-4">Nhập email để nhận mã OTP khôi phục</p>
              <form onSubmit={handleVerify}>
                <InputField id="email" label="Địa chỉ Email" type="email" icon="envelope" value={email} onChange={(e) => setEmail(e.target.value)} required />
                {error && <div className="alert alert-danger py-2 small fw-bold">{error}</div>}
                <Button type="submit" fullWidth className="mt-4 shadow-sm" disabled={isLoading}>
                  {isLoading ? 'Đang gửi...' : 'Gửi mã OTP'}
                </Button>
              </form>
              <div className="mt-4 pt-4 border-top">
                <Link to="/login" className="text-decoration-none fw-bold small d-inline-flex align-items-center gap-2" style={{ color: '#006a6a' }}>
                  <i className="bi bi-arrow-left"></i> Quay lại đăng nhập
                </Link>
              </div>
            </div>
          </main>
        </div>
      </div>
    </div>
  );
};