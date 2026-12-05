import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { InputField } from '../../components/common/InputField';
import { Button } from '../../components/common/Button';
import { AuthSidePanel } from '../../components/auth/AuthSidePanel';
import { authService, type LoginPayload } from '../../services/authService';

const initialForm: LoginPayload = {
  username: '',
  password: '',
};

export const LoginPage: React.FC = () => {
  const navigate = useNavigate();
  const [form, setForm] = useState<LoginPayload>(initialForm);
  const [fieldErrors, setFieldErrors] = useState<{ username?: string; password?: string }>({});
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const { name, value } = e.target;
    setForm((current) => ({ ...current, [name]: value }));
    
    if (fieldErrors[name as keyof typeof fieldErrors]) {
      setFieldErrors(prev => ({ ...prev, [name]: undefined }));
    }
  };

  const validateForm = () => {
    let isValid = true;
    const errors: { username?: string; password?: string } = {};

    if (!form.username) {
      errors.username = "Vui lòng nhập tên đăng nhập hoặc email";
      isValid = false;
    }

    if (!form.password) {
      errors.password = "Vui lòng nhập mật khẩu";
      isValid = false;
    }

    setFieldErrors(errors);
    return isValid;
  };

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!validateForm()) return;

    setIsSubmitting(true);
    try {
      const response = await authService.login(form);
      authService.saveSession(response);
      
      const session = authService.getSession();
      const role = session?.role;

      if (role === 'ROLE_ADMIN') navigate('/admin');
      else if (role === 'ROLE_DOCTOR') navigate('/doctor');
      else if (role === 'ROLE_RECEPTIONIST') navigate('/reception');
      else if (role === 'ROLE_PATIENT') navigate('/patient');
      else navigate('/');
      
    } catch (err) {
      setFieldErrors({ password: 'Tên đăng nhập hoặc mật khẩu không chính xác' });
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="container-fluid p-0 min-vh-100 d-flex font-manrope">
      <div className="row g-0 w-100">
        {/* --- Cột Hình Ảnh Bên Trái --- */}
        <AuthSidePanel
          imageAlt="Đăng nhập"
          title={
            <>
              CHĂM SÓC TẬN TÂM
              <br />
              VÌ TƯƠNG LAI GIA ĐÌNH BẠN.
            </>
          }
          description="Đồng hành cùng sức khỏe của bạn trên từng chặng đường. Từ chẩn đoán đến phục hồi, chúng tôi luôn ưu tiên sự an tâm của gia đình bạn với dịch vụ tận tâm và công nghệ hiện đại."
        />

        {/* --- Cột Form Bên Phải --- */}
        <div className="col-12 col-lg-6 d-flex align-items-center justify-content-center p-3 p-sm-4 p-lg-5 flex-grow-1" style={{ backgroundColor: '#f2f3fc' }}>
          <main className="w-100" style={{ maxWidth: '430px' }}>
            <div className="card border-0 shadow-lg rounded-4 p-4 bg-white">
              
              <div className="text-center mb-4 d-flex flex-column align-items-center">
                 <div className="bg-st-primary rounded-circle d-flex align-items-center justify-content-center mb-2 shadow-sm" style={{ backgroundColor: '#001835', width: '52px', height: '52px' }}>
                    <span className="text-white fw-bolder fs-4 font-manrope">H</span>
                 </div>
                 <h2 className="fw-bold mb-0" style={{ color: '#001835', fontSize: '1.65rem' }}>Cổng thông tin HealthSync</h2>
                 <p className="text-muted small mt-1 mb-0 opacity-75">Đăng nhập để truy cập hệ thống phòng khám</p>
              </div>

              <form onSubmit={handleLogin}>
                <InputField
                  id="username"
                  name="username"
                  label="Tên đăng nhập hoặc Email"
                  type="text"
                  icon="envelope"
                  placeholder="ten@example.com"
                  value={form.username}
                  onChange={handleChange}
                  error={fieldErrors.username}
                />

                <div className="d-flex justify-content-between align-items-center mt-3">
                  <label className="form-label fw-bold text-muted small mb-1" htmlFor="password">Mật khẩu</label>
                  <Link to="/forgot-password" style={{ color: '#006a6a' }} className="text-decoration-none small fw-bold">Quên mật khẩu?</Link>
                </div>
                <InputField
                  id="password"
                  name="password"
                  label=""
                  type="password"
                  icon="lock"
                  placeholder="••••••••"
                  value={form.password}
                  onChange={handleChange}
                  error={fieldErrors.password}
                />

                {/* Đã cập nhật nút: Bỏ inline style background, giữ nguyên class margin/padding/shadow */}
                <Button 
                  type="submit" 
                  fullWidth 
                  className="mt-4 shadow-sm" 
                  disabled={isSubmitting}
                >
                  {isSubmitting ? 'Đang đăng nhập...' : 'Đăng nhập'}
                </Button>

                {/* <div className="mt-4 pt-4 border-top">
                  <p className="text-center text-muted small mb-3">Or continue with</p>
                  <div className="d-flex gap-2">
                    <button type="button" className="btn btn-outline-light border text-dark w-100 d-flex align-items-center justify-content-center gap-2 py-2 rounded-3 hover-bg-light transition-all">
                      <img src="https://www.google.com/favicon.ico" alt="Google" style={{ width: '16px' }} />
                      <span className="small fw-semibold">Google</span>
                    </button>
                    <button type="button" className="btn btn-outline-light border text-dark w-100 d-flex align-items-center justify-content-center gap-2 py-2 rounded-3 hover-bg-light transition-all">
                      <i className="bi bi-apple"></i>
                      <span className="small fw-semibold">Apple ID</span>
                    </button>
                  </div>
                </div> */}
              </form>

              <div className="mt-4 text-center">
                <p className="text-muted small mb-0 opacity-75">
                  Chưa có tài khoản bệnh nhân? <Link to="/register" style={{ color: '#006a6a' }} className="text-decoration-none fw-bold">Đăng ký ngay</Link>
                </p>
              </div>

              {/* <div className="mt-5 pt-4 flex items-center justify-center gap-2 opacity-40 text-center" style={{ borderTop: '1px dashed #dee2e6' }}>
                 <span className="fw-bold text-uppercase" style={{ fontSize: '10px', letterSpacing: '1px' }}>HIPAA Compliant</span>
                 <span className="mx-2 text-muted">|</span>
                 <span className="fw-bold text-uppercase" style={{ fontSize: '10px', letterSpacing: '1px' }}>Secure clinical encryption</span>
              </div> */}
            </div>
          </main>
        </div>

      </div>
    </div>
  );
};