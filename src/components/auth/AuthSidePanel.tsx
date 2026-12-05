import React from 'react';
import { Link } from 'react-router-dom';

const AUTH_HERO_IMAGE =
  'https://lh3.googleusercontent.com/aida-public/AB6AXuBDCIo9RtNA5AAvhsrb29-mY0IcoJK8YurmRPTGxknLgy8M1fRkFSfcme98aHvYbfCsNyIZTMHCe-EgeVftE8vQP0iLuFuXF1E7faEAzud-3qBtZcX4P_7u2b91WcKaKuzACkAsbcYf58qAxp_IO9o8EIarXsSfm8RB7JhdAuKlGIxG_btJJCf7KVYDuY5PYi46MgPrmc_wkJ2eGKQyNOyshiwc4DhR8NfQd45n-pZSxvhqsyTeho6IS8jet-sX0gpupYOarkNBuuPO';

interface AuthSidePanelProps {
  title: React.ReactNode;
  description?: string;
  imageAlt: string;
}

export const AuthSidePanel: React.FC<AuthSidePanelProps> = ({
  title,
  description,
  imageAlt,
}) => {
  return (
    <div
      className="col-12 col-lg-6 d-flex flex-column justify-content-between position-relative overflow-hidden text-white auth-side-panel"
      style={{ backgroundColor: '#001835' }}
    >
      <img
        src={AUTH_HERO_IMAGE}
        alt={imageAlt}
        className="position-absolute top-0 start-0 w-100 h-100"
        style={{ objectFit: 'cover', objectPosition: 'center', opacity: 0.45 }}
      />
      <div
        className="position-absolute top-0 start-0 w-100 h-100"
        style={{
          background:
            'linear-gradient(180deg, rgba(0, 24, 53, 0.72) 0%, rgba(0, 24, 53, 0.45) 50%, rgba(0, 24, 53, 0.85) 100%)',
        }}
      />

      <div className="position-relative z-1 p-3 p-sm-4 p-lg-5 pb-0">
        <Link
          to="/"
          className="text-decoration-none fw-bold d-inline-flex align-items-center gap-2 text-white hover-opacity"
        >
          <i className="bi bi-house-door-fill fs-5"></i>
          <span>Về trang chủ</span>
        </Link>
      </div>

      <div className="position-relative z-1 text-center px-3 px-sm-4 px-lg-5 my-auto py-3 py-lg-4">
        <h1
          className="fw-bold mb-0"
          style={{
            fontSize: 'clamp(1.4rem, 3vw, 2.9rem)',
            lineHeight: 1.2,
          }}
        >
          {title}
        </h1>
      </div>

      <div className="position-relative z-1 p-3 p-sm-4 p-lg-5 pt-0">
        {description && (
          <p className="text-white opacity-75 mb-0 small d-none d-sm-block" style={{ maxWidth: '520px' }}>
            {description}
          </p>
        )}
      </div>

      <style>{`
        .auth-side-panel {
          min-height: clamp(160px, 24vh, 220px);
        }
        @media (min-width: 992px) {
          .auth-side-panel {
            height: 100vh;
            min-height: 100vh;
          }
        }
      `}</style>
    </div>
  );
};
