import React, { useEffect, useState } from 'react';
import { AdminLayout } from '../../components/layout/AdminLayout';
import { specialtyApi } from '../../services/adminService';
import type { Specialty } from '../../types/models/Specialty';
import { ToastNotification } from '../../components/common/ToastNotification';
import type { ToastType } from '../../components/common/ToastNotification';
import { InputField } from '../../components/common/InputField';

export const AdminSpecialtiesPage: React.FC = () => {
  const [showModal, setShowModal] = useState(false);
  const [specialties, setSpecialties] = useState<Specialty[]>([]);
  const [loading, setLoading] = useState(false);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [formData, setFormData] = useState({ name: '', description: '' });
  const [deletingId, setDeletingId] = useState<number | null>(null);
  const [toast, setToast] = useState<{ show: boolean, message: string, type: ToastType }>({ show: false, message: '', type: 'success' });
  const [searchQuery, setSearchQuery] = useState('');
  const [currentPage, setCurrentPage] = useState(1);
  const itemsPerPage = 5;

  const showToast = (message: string, type: ToastType) => setToast({ show: true, message, type });

  useEffect(() => { loadSpecialties(); }, []);

  const loadSpecialties = async () => {
    setLoading(true);
    try {
      const data = await specialtyApi.getAll();
      setSpecialties(data);
    } catch (error) { console.error(error); } 
    finally { setLoading(false); }
  };

  const handleAddNew = () => {
    setEditingId(null);
    setFormData({ name: '', description: '' });
    setShowModal(true);
  };

  const handleEdit = (specialty: Specialty) => {
    setEditingId(specialty.id || null);
    setFormData({ name: specialty.name, description: specialty.description });
    setShowModal(true);
  };

  const handleDelete = (id: number | undefined) => { setDeletingId(id || null); };

  const confirmDelete = async () => {
    if (!deletingId) return;
    try {
      await specialtyApi.delete(deletingId);
      await loadSpecialties();
      showToast('Xóa chuyên khoa thành công!', 'success');
    } catch (error) {
      console.error(error);
      const errorMessage = error instanceof Error ? error.message : 'Xóa chuyên khoa thất bại!';
      showToast(errorMessage && errorMessage !== 'Đã xảy ra lỗi' ? errorMessage : 'Xóa chuyên khoa thất bại!', 'error');
    } finally {
      setDeletingId(null);
    }
  };

  const handleSave = async () => {
    try {
      if (editingId) {
        await specialtyApi.update(editingId, formData);
        showToast('Cập nhật chuyên khoa thành công!', 'success');
      } else {
        await specialtyApi.create(formData);
        showToast('Tạo chuyên khoa thành công!', 'success');
      }
      setShowModal(false);
      await loadSpecialties();
    } catch (error: any) {
      console.error(error);
      const errorMessage = error instanceof Error ? error.message : 'Lưu chuyên khoa thất bại!';
      showToast(errorMessage !== 'Something went wrong' ? errorMessage : 'Lưu chuyên khoa thất bại! Chuyên khoa có thể đã tồn tại.', 'error');
    }
  };

  const getIconClass = (name: string) => {
    const lower = name.toLowerCase();
    if (lower.includes('cardio')) return 'bi bi-heart-pulse-fill';
    if (lower.includes('neuro')) return 'bi bi-person-bounding-box';
    if (lower.includes('pediat')) return 'bi bi-emoji-smile-fill';
    if (lower.includes('derma')) return 'bi bi-bandaid-fill';
    if (lower.includes('onco')) return 'bi bi-virus';
    return 'bi bi-tags-fill';
  };

  const getColorClass = (name: string) => {
    const colors = ['#001835', '#006a6a', '#455f87', '#0f2d52', '#004f4f'];
    const sum = name.split('').reduce((a, c) => a + c.charCodeAt(0), 0);
    return colors[sum % colors.length];
  };

  const filteredSpecialties = specialties.filter(s =>
    s.name.toLowerCase().includes(searchQuery.toLowerCase()) ||
    s.description.toLowerCase().includes(searchQuery.toLowerCase())
  );

  const totalPages = Math.ceil(filteredSpecialties.length / itemsPerPage) || 1;
  const indexOfLastItem = currentPage * itemsPerPage;
  const indexOfFirstItem = indexOfLastItem - itemsPerPage;
  const currentSpecialties = filteredSpecialties.slice(indexOfFirstItem, indexOfLastItem);

  return (
    <AdminLayout>
      <div className="mx-auto font-manrope w-100" style={{ maxWidth: '1320px' }}>
        <div className="d-flex flex-column flex-sm-row justify-content-between align-items-sm-center gap-3 mb-3 mb-md-4">
          <div>
            <h2 className="fw-bolder text-dark mb-1" style={{ color: '#001835' }}>Quản lý Chuyên khoa</h2>
            <p className="text-muted small mb-0">Cấu hình và theo dõi các bộ phận lâm sàng và lĩnh vực chuyên môn y tế.</p>
          </div>
          <button className="btn fw-bold px-4 py-2 d-inline-flex align-items-center justify-content-center gap-2 rounded-3 shadow-sm text-white transition-all active-scale" style={{ backgroundColor: '#001835' }} onClick={handleAddNew}>
            <i className="bi bi-plus-lg fs-5"></i> Thêm Chuyên khoa mới
          </button>
        </div>

        {/* Thống kê */}
        {/* <div className="row g-4 mb-4">
          <div className="col-md-6">
            <div className="card border-0 shadow-sm rounded-4 p-4 d-flex flex-row align-items-center gap-4 bg-white border-start border-4" style={{ borderColor: '#001835' }}>
              <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '60px', height: '60px' }}>
                <i className="bi bi-tags-fill fs-3" style={{ color: '#001835' }}></i>
              </div>
              <div>
                <p className="text-muted fw-bold mb-1 text-uppercase" style={{ fontSize: '11px', letterSpacing: '1px' }}>Chuyên khoa hoạt động</p>
                <h2 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>{specialties.length}</h2>
              </div>
            </div>
          </div>
          <div className="col-md-6">
            <div className="card border-0 shadow-sm rounded-4 p-4 d-flex flex-row align-items-center gap-4 bg-white border-start border-4" style={{ borderColor: '#006a6a' }}>
              <div className="bg-light rounded-circle d-flex align-items-center justify-content-center" style={{ width: '60px', height: '60px' }}>
                <i className="bi bi-graph-up-arrow fs-3" style={{ color: '#006a6a' }}></i>
              </div>
              <div>
                <p className="text-muted fw-bold mb-1 text-uppercase" style={{ fontSize: '11px', letterSpacing: '1px' }}>Bộ phận bận nhất</p>
                <h2 className="fw-bolder mb-0 font-manrope" style={{ color: '#001835' }}>Tim mạch</h2>
              </div>
            </div>
          </div>
        </div> */}

        <div className="card border-0 shadow-sm rounded-4 overflow-hidden mb-4">
          <div className="card-header bg-white border-bottom p-3 p-md-4 d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-3">
            <h5 className="mb-0 fw-bold font-manrope" style={{ color: '#001835' }}>Danh sách Chuyên khoa</h5>
            <div className="input-group w-100" style={{ maxWidth: '300px' }}>
              <span className="input-group-text bg-light border-0"><i className="bi bi-search text-muted"></i></span>
              <input
                type="text"
                className="form-control bg-light border-0 py-2"
                placeholder="Tìm chuyên khoa..."
                value={searchQuery}
                onChange={(e) => { setSearchQuery(e.target.value); setCurrentPage(1); }}
              />
            </div>
          </div>
          <div className="table-responsive d-none d-md-block">
            <table className="table table-hover align-middle mb-0">
              <thead className="bg-light">
                <tr className="text-uppercase text-muted fw-bold" style={{ fontSize: '12px' }}>
                  <th className="py-3 px-4" style={{ width: '30%' }}>Tên Chuyên khoa</th>
                  <th className="py-3 px-4">Mô tả</th>
                  <th className="py-3 px-4 text-end" style={{ width: '120px' }}>Thao tác</th>
                </tr>
              </thead>
              <tbody className="border-top-0">
                {loading && <tr><td colSpan={3} className="text-center py-5"><div className="spinner-border text-primary"></div></td></tr>}
                {!loading && currentSpecialties.length === 0 && <tr><td colSpan={3} className="text-center py-5 text-muted">Không tìm thấy chuyên khoa.</td></tr>}
                {!loading && currentSpecialties.map((specialty) => (
                  <tr key={specialty.id}>
                    <td className="px-4 py-3">
                      <div className="d-flex align-items-center gap-3">
                        <div className="rounded-circle d-flex align-items-center justify-content-center bg-light shadow-sm flex-shrink-0" style={{ width: '40px', height: '40px', color: getColorClass(specialty.name) }}>
                          <i className={`${getIconClass(specialty.name)} fs-5`}></i>
                        </div>
                        <span className="fw-bold font-manrope" style={{ color: '#001835', fontSize: '16px' }}>{specialty.name}</span>
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <span className="text-muted small fw-medium">{specialty.description}</span>
                    </td>
                    <td className="px-4 py-3 text-end text-nowrap">
                      <button type="button" onClick={() => handleEdit(specialty)} className="btn btn-link text-primary p-0 me-3"><i className="bi bi-pencil-square fs-5"></i></button>
                      <button type="button" onClick={() => handleDelete(specialty.id)} className="btn btn-link text-danger p-0"><i className="bi bi-trash fs-5"></i></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="d-md-none p-3 d-flex flex-column gap-3">
            {loading && <div className="text-center py-4"><div className="spinner-border text-primary"></div></div>}
            {!loading && currentSpecialties.length === 0 && <div className="text-center py-4 text-muted">Không tìm thấy chuyên khoa.</div>}
            {!loading && currentSpecialties.map((specialty) => (
              <div key={specialty.id} className="border rounded-4 p-3 bg-white shadow-sm d-flex flex-column gap-2">
                <div className="d-flex justify-content-between align-items-center gap-2">
                  <div className="d-flex align-items-center gap-2">
                    <div className="rounded-circle d-flex align-items-center justify-content-center bg-light flex-shrink-0" style={{ width: '36px', height: '36px', color: getColorClass(specialty.name) }}>
                      <i className={`${getIconClass(specialty.name)} fs-6`}></i>
                    </div>
                    <span className="fw-bold font-manrope" style={{ color: '#001835' }}>{specialty.name}</span>
                  </div>
                  <div className="d-flex gap-2">
                    <button type="button" onClick={() => handleEdit(specialty)} className="btn btn-sm btn-light text-primary"><i className="bi bi-pencil-square"></i></button>
                    <button type="button" onClick={() => handleDelete(specialty.id)} className="btn btn-sm btn-light text-danger"><i className="bi bi-trash"></i></button>
                  </div>
                </div>
                <p className="text-muted small mb-0">{specialty.description}</p>
              </div>
            ))}
          </div>
          
          {totalPages > 1 && (
            <div className="card-footer bg-white border-top p-3 p-md-4 d-flex flex-wrap gap-2 justify-content-between align-items-center">
              <span className="text-muted small">Hiển thị {currentSpecialties.length} / {filteredSpecialties.length} chuyên khoa</span>
              <div className="d-flex flex-wrap gap-2">
                <button className="btn btn-sm btn-outline-light border text-dark px-3 rounded-3" onClick={() => setCurrentPage(p => Math.max(1, p - 1))} disabled={currentPage === 1}>Trước</button>
                {Array.from({ length: totalPages }, (_, i) => i + 1).map(page => (
                  <button key={page} className={`btn btn-sm px-3 rounded-3 ${currentPage === page ? 'text-white' : 'btn-outline-light border text-dark'}`} style={{ backgroundColor: currentPage === page ? '#001835' : 'transparent' }} onClick={() => setCurrentPage(page)}>{page}</button>
                ))}
                <button className="btn btn-sm btn-outline-light border text-dark px-3 rounded-3" onClick={() => setCurrentPage(p => Math.min(totalPages, p + 1))} disabled={currentPage === totalPages}>Tiếp</button>
              </div>
            </div>
          )}
        </div>

        <ToastNotification show={toast.show} message={toast.message} type={toast.type} onClose={() => setToast({ ...toast, show: false })} />

        {/* --- Modal Thêm/Chỉnh sửa --- */}
        {showModal && (
          <>
            <div className="modal-backdrop fade show" style={{ backdropFilter: 'blur(5px)', backgroundColor: 'rgba(0,24,53,0.5)' }}></div>
            <div className="modal fade show d-block" tabIndex={-1}>
              <div className="modal-dialog modal-dialog-centered">
                <div className="modal-content rounded-4 border-0 shadow-lg overflow-hidden">
                  <div className="modal-header bg-white py-4 px-4 border-bottom">
                    <h5 className="modal-title fw-bold font-manrope" style={{ color: '#001835' }}>{editingId ? 'Chỉnh sửa Chuyên khoa' : 'Thêm Chuyên khoa mới'}</h5>
                    <button type="button" className="btn-close" onClick={() => setShowModal(false)}></button>
                  </div>
                  <div className="modal-body p-4 p-md-5">
                    <div className="mb-4">
                      <InputField id="name" label="Tên Chuyên khoa" type="text" icon="tags" placeholder="vd. Tim mạch" value={formData.name} onChange={(e) => setFormData({ ...formData, name: e.target.value })} />
                    </div>
                    <div className="mb-3">
                      <label className="form-label fw-bold text-muted small">Mô tả</label>
                      <textarea className="form-control py-3 bg-light border-0 shadow-sm" placeholder="Nhập mô tả chuyên khoa" rows={4} value={formData.description} onChange={(e) => setFormData({ ...formData, description: e.target.value })}></textarea>
                    </div>
                  </div>
                  <div className="modal-footer bg-light py-3 px-4 border-top-0">
                    <button type="button" onClick={() => setShowModal(false)} className="btn btn-link text-muted fw-bold text-decoration-none px-4">Hủy</button>
                    <button type="button" onClick={handleSave} className="btn text-white fw-bold px-4 rounded-3 shadow-sm" style={{ backgroundColor: '#006a6a' }}>
                      {editingId ? 'Cập nhật Chuyên khoa' : 'Tạo Chuyên khoa'}
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </>
        )}

        {/* Modal Xác nhận Xóa */}
        {deletingId && (
          <>
            <div className="modal-backdrop fade show" style={{ backdropFilter: 'blur(5px)', backgroundColor: 'rgba(0,24,53,0.5)' }}></div>
            <div className="modal fade show d-block" tabIndex={-1}>
              <div className="modal-dialog modal-dialog-centered modal-sm">
                <div className="modal-content rounded-4 border-0 shadow">
                  <div className="modal-body p-4 text-center">
                    <div className="text-danger mb-3">
                      <i className="bi bi-exclamation-circle" style={{ fontSize: '3rem' }}></i>
                    </div>
                    <h5 className="fw-bold mb-2 font-manrope" style={{ color: '#001835' }}>Xác nhận Xóa</h5>
                    <p className="text-muted mb-4 small">Bạn có chắc muốn xóa chuyên khoa này không? Hành động này không thể hoàn tác.</p>
                    <div className="d-flex justify-content-center gap-2">
                      <button type="button" className="btn btn-light rounded-3 px-4 fw-medium" onClick={() => setDeletingId(null)}>Hủy</button>
                      <button type="button" className="btn btn-danger rounded-3 px-4 fw-medium" onClick={confirmDelete}>Xóa</button>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </>
        )}
      </div>
    </AdminLayout>
  );
};
