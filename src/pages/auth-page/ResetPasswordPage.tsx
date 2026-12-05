import React, { useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { InputField } from '../../components/common/InputField';
import { Button } from '../../components/common/Button';
import { AuthSidePanel } from '../../components/auth/AuthSidePanel';
import { authService } from '../../services/authService';

export const ResetPasswordPage: React.FC = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const email = (location.state as any)?.email || '';
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');

  const handleResetPassword = (e: React.FormEvent) => {
    e.preventDefault();
    if (password !== confirmPassword) { setError("Mật khẩu không khớp."); return; }
    if (password.length < 8) { setError("Mật khẩu tối thiểu 8 ký tự."); return; }
    authService.resetPassword({ email, newPassword: password })
      .then(() => { alert("Đổi mật khẩu thành công!"); navigate('/login'); })
      .catch((err) => setError(err?.message || 'Lỗi.'))
  };

  return (
    <div className="container-fluid p-0 min-vh-100 d-flex font-manrope">
      <div className="row g-0 w-100">
        <AuthSidePanel
          imageAlt="Đặt lại mật khẩu"
          title={
            <>
              CẬP NHẬT
              <br />
              BẢO MẬT TÀI KHOẢN.
            </>
          }
        />

        <div className="col-12 col-lg-6 d-flex align-items-center justify-content-center p-3 p-sm-4 p-lg-5 flex-grow-1" style={{ backgroundColor: '#f2f3fc' }}>
          <main className="w-100" style={{ maxWidth: '430px' }}>
            <div className="card border-0 shadow-lg rounded-4 p-4 bg-white">
              <h2 className="fw-bold mb-2 text-center" style={{ color: '#001835' }}>Mật khẩu mới</h2>
              <p className="text-muted small text-center mb-4">Thiết lập mật khẩu bảo mật mới</p>
              <form onSubmit={handleResetPassword}>
                <InputField id="new_password" label="Mật khẩu mới" type="password" icon="lock" placeholder="Tối thiểu 8 ký tự" value={password} onChange={(e) => setPassword(e.target.value)} required />
                <InputField id="confirm_password" label="Xác nhận mật khẩu" type="password" icon="shield-check" placeholder="Nhập lại mật khẩu mới" value={confirmPassword} onChange={(e) => setConfirmPassword(e.target.value)} error={error} required />
                <Button type="submit" fullWidth className="mt-4 shadow-sm">
                  Cập nhật mật khẩu
                </Button>
              </form>
            </div>
          </main>
        </div>
      </div>
    </div>
  );
};