import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { InputField } from '../../components/common/InputField';
import { Button } from '../../components/common/Button';
import { authService, type RegisterPayload } from '../../services/authService';

const initialForm: RegisterPayload = {
  firstName: '',
  lastName: '',
  username: '',
  password: '',
  passwordConfirmation: '',
  phone: '',
  active: true,
  email: '',
  address: '',
  dob: '',
  gender: true,
};

export const RegisterPage: React.FC = () => {
  const navigate = useNavigate();
  const [form, setForm] = useState<RegisterPayload>(initialForm);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<keyof RegisterPayload, string>>>({});
  const [globalError, setGlobalError] = useState('');
  const [success, setSuccess] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    const { name, value } = e.target;
    setForm((current) => ({
      ...current,
      [name]: name === 'gender' ? value === 'true' : value,
    }));
    if (fieldErrors[name as keyof RegisterPayload]) {
      setFieldErrors(prev => ({ ...prev, [name]: undefined }));
    }
  };

  const validateForm = () => {
    const errors: Partial<Record<keyof RegisterPayload, string>> = {};
    let isValid = true;
    if (!form.email.includes('@')) { errors.email = 'Email không hợp lệ.'; isValid = false; }
    if (form.phone.length < 10) { errors.phone = 'SĐT tối thiểu 10 số.'; isValid = false; }
    if (form.password !== form.passwordConfirmation) { errors.passwordConfirmation = 'Mật khẩu không khớp.'; isValid = false; }
    setFieldErrors(errors);
    return isValid;
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validateForm()) return;
    setGlobalError('');
    setSuccess('');
    setIsSubmitting(true);
    try {
      await authService.register(form);
      setSuccess('Đăng ký thành công! Đang chuyển hướng...');
      setTimeout(() => navigate('/login'), 1500);
    } catch (err) {
      setGlobalError(err instanceof Error ? err.message : 'Đăng ký thất bại.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div
      className="container-fluid min-vh-100 d-flex flex-column p-0 font-manrope"
      style={{ backgroundColor: '#f2f3fc' }}
    >
      <div className="w-100 px-3 px-sm-4 px-lg-5 pt-3 pb-2 flex-shrink-0">
        <Link
          to="/"
          className="text-decoration-none fw-bold d-inline-flex align-items-center gap-2 hover-opacity"
          style={{ color: '#001835' }}
        >
          <i className="bi bi-house-door-fill fs-5"></i>
          <span>Về trang chủ</span>
        </Link>
      </div>

      <div className="flex-grow-1 d-flex align-items-center justify-content-center px-3 px-md-4 pb-3">
        <main className="w-100" style={{ maxWidth: '980px' }}>
          <div className="card border-0 shadow-lg rounded-4 px-3 py-3 p-md-4 bg-white">
            <div className="text-center pb-2 mb-3 border-bottom">
              <h2 className="fw-bold mb-0" style={{ color: '#001835', fontSize: '1.5rem' }}>
                Đăng ký tài khoản bệnh nhân
              </h2>
              <p className="text-muted small mt-1 mb-0 opacity-75">
                Tạo tài khoản bảo mật để đặt lịch khám và theo dõi hồ sơ sức khỏe
              </p>
            </div>

          <form onSubmit={handleRegister}>
            {globalError && <div className="alert alert-danger py-2 small fw-bold mb-3">{globalError}</div>}
            {success && <div className="alert alert-success py-2 small fw-bold mb-3">{success}</div>}

            <div className="row g-2 g-md-3 text-start register-compact-grid">
              <div className="col-12 col-sm-6 col-lg-4">
                <InputField id="firstName" name="firstName" label="Họ" type="text" value={form.firstName} onChange={handleChange} required />
              </div>
              <div className="col-12 col-sm-6 col-lg-4">
                <InputField id="lastName" name="lastName" label="Tên" type="text" value={form.lastName} onChange={handleChange} required />
              </div>
              <div className="col-12 col-sm-6 col-lg-4">
                <InputField id="username" name="username" label="Tên đăng nhập" type="text" value={form.username} onChange={handleChange} required />
              </div>

              <div className="col-12 col-sm-6 col-lg-4">
                <InputField id="dob" name="dob" label="Ngày sinh" type="date" value={form.dob} onChange={handleChange} required />
              </div>
              <div className="col-12 col-sm-6 col-lg-4">
                <div className="mb-2">
                  <label htmlFor="gender" className="form-label fw-bold text-muted small mb-1">Giới tính</label>
                  <select id="gender" name="gender" className="form-select py-2 bg-light border-0" value={String(form.gender)} onChange={handleChange}>
                    <option value="true">Nam</option>
                    <option value="false">Nữ</option>
                  </select>
                </div>
              </div>
              <div className="col-12 col-sm-6 col-lg-4">
                <InputField id="phone" name="phone" label="Số điện thoại" type="tel" value={form.phone} onChange={handleChange} error={fieldErrors.phone} required />
              </div>

              <div className="col-12 col-lg-5">
                <InputField id="email" name="email" label="Email" type="email" icon="envelope" value={form.email} onChange={handleChange} error={fieldErrors.email} required />
              </div>
              <div className="col-12 col-lg-7">
                <InputField id="address" name="address" label="Địa chỉ" type="text" value={form.address} onChange={handleChange} required />
              </div>

              <div className="col-12 col-sm-6">
                <InputField id="password" name="password" label="Mật khẩu" type="password" value={form.password} onChange={handleChange} error={fieldErrors.password} required />
              </div>
              <div className="col-12 col-sm-6">
                <InputField id="passwordConfirmation" name="passwordConfirmation" label="Xác nhận mật khẩu" type="password" value={form.passwordConfirmation} onChange={handleChange} error={fieldErrors.passwordConfirmation} required />
              </div>
            </div>

            <div className="d-flex flex-column align-items-center gap-2 mt-2 pt-3 border-top">
              <Button type="submit" className="px-5 py-2 shadow-sm" disabled={isSubmitting}>
                {isSubmitting ? 'Đang đăng ký...' : 'Hoàn tất đăng ký'}
              </Button>
              <p className="text-muted small mb-0">
                Đã có tài khoản?{' '}
                <Link to="/login" style={{ color: '#006a6a' }} className="text-decoration-none fw-bold">
                  Đăng nhập
                </Link>
              </p>
            </div>
          </form>
        </div>
      </main>
      </div>

      <style>{`
        .register-compact-grid .mb-3 {
          margin-bottom: 0.25rem !important;
        }
        .register-compact-grid .form-control,
        .register-compact-grid .form-select {
          padding-top: 0.375rem !important;
          padding-bottom: 0.375rem !important;
        }
      `}</style>
    </div>
  );
};