import React, { useState, useEffect, useRef, useCallback } from 'react';
import { aiTriageApi, type ChatMessage, type ChatTriageResponse } from '../../services/aiTriageService';
import { AiDoctorCard } from './AiDoctorCard';

// ─── Types ───────────────────────────────────────────────────────────────────

interface DisplayMessage {
  id: string;
  role: 'user' | 'bot';
  content: string;
  disclaimer?: string;
  triageResult?: ChatTriageResponse;
  timestamp: Date;
}

// ─── Constants ────────────────────────────────────────────────────────────────

const CHAT_HISTORY_KEY = 'chatHistory';

const QUICK_PROMPTS = [
  { label: '🤕 Đau đầu, chóng mặt',          value: 'Tôi bị đau đầu và chóng mặt thường xuyên' },
  { label: '👶 Con tôi bị sốt',               value: 'Con tôi 3 tuổi bị sốt cao và ho nhiều' },
  { label: '🌸 Rối loạn kinh nguyệt',         value: 'Tôi bị rối loạn kinh nguyệt và đau bụng dưới' },
  { label: '👃 Viêm xoang, ngạt mũi',         value: 'Tôi bị viêm xoang, ngạt mũi và đau đầu' },
  { label: '👨‍⚕️ Gợi ý bác sĩ & lịch trống', value: 'Gợi ý bác sĩ và lịch khám trống gần nhất' },
];

const WELCOME_MESSAGE: DisplayMessage = {
  id: 'welcome',
  role: 'bot',
  content: 'Xin chào! Tôi là trợ lý tư vấn Minh Ngọc 👋\n\nHãy mô tả triệu chứng hoặc vấn đề sức khỏe của bạn, tôi sẽ gợi ý chuyên khoa phù hợp và danh sách bác sĩ có thể giúp bạn.\n\n📋 Các chuyên khoa hiện có:\n• Nội tổng quát\n• Nhi khoa\n• Sản - Phụ khoa\n• Tai Mũi Họng',
  timestamp: new Date(),
};

const generateId = () => Math.random().toString(36).substring(2, 9);

// ─── Component ───────────────────────────────────────────────────────────────

export const ChatWidget: React.FC = () => {
  const [isOpen, setIsOpen]         = useState(false);
  const [messages, setMessages]     = useState<DisplayMessage[]>([WELCOME_MESSAGE]);
  const [inputValue, setInputValue] = useState('');
  const [isLoading, setIsLoading]   = useState(false);
  const [conversationHistory, setConversationHistory] = useState<ChatMessage[]>([]);

  const messagesEndRef = useRef<HTMLDivElement>(null);
  const inputRef       = useRef<HTMLInputElement>(null);

  // ── Khôi phục lịch sử từ sessionStorage ──────────────────────────────────
  useEffect(() => {
    try {
      const saved = sessionStorage.getItem(CHAT_HISTORY_KEY);
      if (!saved) return;
      const parsed = JSON.parse(saved);
      if (parsed.messages?.length) {
        setMessages(parsed.messages.map((m: DisplayMessage) => ({
          ...m,
          timestamp: new Date(m.timestamp),
        })));
      }
      if (parsed.conversationHistory) setConversationHistory(parsed.conversationHistory);
    } catch { /* ignore */ }
  }, []);

  // ── Lưu lịch sử vào sessionStorage ───────────────────────────────────────
  useEffect(() => {
    if (isLoading) return;
    try {
      sessionStorage.setItem(CHAT_HISTORY_KEY, JSON.stringify({ messages, conversationHistory }));
    } catch { /* ignore */ }
  }, [messages, conversationHistory, isLoading]);

  // ── Auto-scroll ───────────────────────────────────────────────────────────
  useEffect(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isLoading]);

  // ── Focus input khi mở ───────────────────────────────────────────────────
  useEffect(() => {
    if (isOpen) setTimeout(() => inputRef.current?.focus(), 100);
  }, [isOpen]);

  // ─── sendMessage ──────────────────────────────────────────────────────────

  const sendMessage = useCallback(async (messageText: string) => {
    if (!messageText.trim() || isLoading) return;

    // 1. Thêm user message
    const userMsg: DisplayMessage = {
      id: generateId(),
      role: 'user',
      content: messageText.trim(),
      timestamp: new Date(),
    };
    setMessages(prev => [...prev, userMsg]);
    setInputValue('');
    setIsLoading(true);

    try {
      // 2. Gọi API tư vấn triệu chứng & gợi ý bác sĩ
      const result: ChatTriageResponse = await aiTriageApi.triage({
        userMessage: messageText.trim(),
        conversationHistory,
      });

      // 3. Thêm bot response
      const hasRecommendation = Boolean(
        result.specialty || (result.suggestedDoctors && result.suggestedDoctors.length > 0),
      );
      const botMsg: DisplayMessage = {
        id: generateId(),
        role: 'bot',
        content: result.replyText || '',
        triageResult: result,
        disclaimer: hasRecommendation ? 'Đây chỉ là gợi ý ban đầu, không thay thế chẩn đoán của bác sĩ.' : undefined,
        timestamp: new Date(),
      };
      setMessages(prev => [...prev, botMsg]);

      // 4. Cập nhật conversation history
      setConversationHistory(prev => [
        ...prev,
        { role: 'user',  content: messageText.trim() },
        { role: 'model', content: result.replyText || '' },
      ]);

    } catch {
      const errMsg: DisplayMessage = {
        id: generateId(),
        role: 'bot',
        content: 'Có lỗi xảy ra. Vui lòng thử lại sau.',
        timestamp: new Date(),
      };
      setMessages(prev => [...prev, errMsg]);
    } finally {
      setIsLoading(false);
    }
  }, [isLoading, conversationHistory]);

  // ─── Handlers ──────────────────────────────────────────────────────────────

  const handleSend        = () => sendMessage(inputValue);
  const handleQuickPrompt = (v: string) => sendMessage(v);
  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend(); }
  };
  const handleClearChat = () => {
    setMessages([WELCOME_MESSAGE]);
    setConversationHistory([]);
    setIsLoading(false);
    sessionStorage.removeItem(CHAT_HISTORY_KEY);
  };

  // ─── Render ────────────────────────────────────────────────────────────────

  return (
    <>
      {/* ===== CSS ===== */}
      <style>{`
        @keyframes chatPulse {
          0%   { box-shadow: 0 0 0 0   rgba(0,106,106,0.4); }
          70%  { box-shadow: 0 0 0 12px rgba(0,106,106,0);   }
          100% { box-shadow: 0 0 0 0   rgba(0,106,106,0);   }
        }
        @keyframes dotBounce {
          0%,80%,100% { transform: scale(0.6); opacity: 0.4; }
          40%         { transform: scale(1);   opacity: 1;   }
        }
        @keyframes slideUp {
          from { opacity:0; transform: translateY(16px) scale(0.97); }
          to   { opacity:1; transform: translateY(0)    scale(1);    }
        }
        .chat-fab { animation: chatPulse 2.5s infinite; transition: transform 0.2s; }
        .chat-fab:hover { transform: scale(1.08); }
        .chat-window { animation: slideUp 0.25s ease; }
        .typing-dot {
          width:8px; height:8px; border-radius:50%;
          background: var(--st-secondary); display:inline-block;
          animation: dotBounce 1.2s infinite ease-in-out;
        }
        .typing-dot:nth-child(2) { animation-delay:.2s; }
        .typing-dot:nth-child(3) { animation-delay:.4s; }
        .chat-messages::-webkit-scrollbar { width:4px; }
        .chat-messages::-webkit-scrollbar-thumb { background:#ccc; border-radius:2px; }
        .chat-input:focus { outline:none; box-shadow:0 0 0 2px rgba(0,106,106,0.25) !important; }
        .quick-prompt-btn:hover { background-color:var(--st-secondary) !important; color:white !important; }
      `}</style>

      {/* ===== FAB Button ===== */}
      <button
        className="btn chat-fab d-flex align-items-center justify-content-center"
        style={{
          position:'fixed', bottom:'24px', right:'24px', zIndex:9999,
          width:'58px', height:'58px', borderRadius:'50%',
          backgroundColor:'var(--st-secondary)', color:'white', border:'none', fontSize:'1.5rem',
        }}
        onClick={() => setIsOpen(o => !o)}
        title="Tư vấn triệu chứng AI"
        aria-label="Mở chatbot tư vấn"
      >
        {isOpen ? <i className="bi bi-x-lg"></i> : <i className="bi bi-chat-heart-fill"></i>}
        {!isOpen && messages.length > 1 && (
          <span className="position-absolute top-0 end-0 badge rounded-pill bg-danger"
                style={{ fontSize:'0.6rem', padding:'3px 5px' }}>AI</span>
        )}
      </button>

      {/* ===== Chat Window ===== */}
      {isOpen && (
        <div className="chat-window d-flex flex-column"
          style={{
            position:'fixed', bottom:'94px', right:'24px', zIndex:9998,
            width:'380px', height:'560px', borderRadius:'16px', overflow:'hidden',
            boxShadow:'0 20px 60px rgba(0,0,0,0.18)', backgroundColor:'#fff',
          }}
        >
          {/* Header */}
          <div style={{
            background:'linear-gradient(135deg, var(--st-primary) 0%, var(--st-secondary) 100%)',
            padding:'12px 16px', flexShrink:0,
          }}>
            <div className="d-flex align-items-center gap-2">
              <div className="d-flex align-items-center justify-content-center rounded-circle flex-shrink-0"
                style={{ width:'40px', height:'40px', background:'rgba(255,255,255,0.2)', fontSize:'1.2rem' }}>
                🩺
              </div>
              <div className="flex-grow-1">
                <div className="fw-semibold text-white" style={{ fontSize:'0.9rem', lineHeight:1.2 }}>
                  Trợ lý tư vấn Minh Ngọc
                </div>
                <div className="d-flex align-items-center gap-1">
                  <span style={{ width:'7px', height:'7px', borderRadius:'50%', backgroundColor:'#4ade80', display:'inline-block' }}></span>
                  <span style={{ color:'rgba(255,255,255,0.75)', fontSize:'0.72rem' }}>Trực tuyến • Phản hồi ngay</span>
                </div>
              </div>
              <div className="d-flex gap-1">
                <button className="btn btn-sm p-1" style={{ color:'rgba(255,255,255,0.7)', fontSize:'0.75rem' }}
                  onClick={handleClearChat} title="Xóa lịch sử">
                  <i className="bi bi-arrow-clockwise"></i>
                </button>
                <button className="btn btn-sm p-1" style={{ color:'rgba(255,255,255,0.7)' }}
                  onClick={() => setIsOpen(false)} title="Thu nhỏ">
                  <i className="bi bi-dash-lg"></i>
                </button>
              </div>
            </div>
          </div>

          {/* Messages */}
          <div className="chat-messages flex-grow-1 overflow-auto"
            style={{ padding:'12px', backgroundColor:'#f8f9fa' }}>

            {messages.map((msg, index) => (
              <div key={msg.id}>

                {/* User bubble */}
                {msg.role === 'user' && (
                  <div className="d-flex justify-content-end mb-2">
                    <div style={{
                      maxWidth:'78%', padding:'8px 12px',
                      borderRadius:'14px 14px 2px 14px',
                      backgroundColor:'var(--st-secondary)', color:'white',
                      fontSize:'0.85rem', lineHeight:1.4, wordBreak:'break-word',
                    }}>
                      {msg.content}
                    </div>
                  </div>
                )}

                {/* Bot bubble */}
                {msg.role === 'bot' && (
                  <div className="d-flex flex-column mb-3">
                    <div className="d-flex align-items-start gap-2">
                      {/* Avatar */}
                      <div className="d-flex align-items-center justify-content-center rounded-circle flex-shrink-0"
                        style={{ width:'28px', height:'28px', backgroundColor:'var(--st-secondary)', fontSize:'0.85rem', marginTop:'2px' }}>
                        🩺
                      </div>

                      <div style={{ maxWidth:'calc(100% - 36px)' }}>
                        {/* Text bubble */}
                        <div style={{
                          padding:'8px 12px', borderRadius:'14px 14px 14px 2px',
                          backgroundColor:'white', border:'1px solid #e9ecef',
                          fontSize:'0.85rem', lineHeight:1.5,
                          wordBreak:'break-word', whiteSpace:'pre-wrap',
                          boxShadow:'0 1px 3px rgba(0,0,0,0.05)',
                        }}>
                          {msg.content}
                        </div>

                        {/* Disclaimer */}
                        {msg.disclaimer && (
                          <div className="mt-1" style={{
                            padding:'6px 10px', borderRadius:'8px',
                            backgroundColor:'#fff8e1', border:'1px solid #ffe082',
                            fontSize:'0.72rem', color:'#8d6e1a', lineHeight:1.4,
                          }}>
                            ⚠️ {msg.disclaimer}
                          </div>
                        )}

                        {/* Specialty badge */}
                        {msg.triageResult?.specialty && (
                          <div className="mt-2">
                            <span className="badge" style={{
                              backgroundColor:'rgba(0,106,106,0.12)', color:'var(--st-secondary)',
                              fontSize:'0.75rem', fontWeight:600, padding:'5px 10px', borderRadius:'20px',
                            }}>
                              <i className="bi bi-hospital me-1"></i>
                              Chuyên khoa: {msg.triageResult.specialty.name}
                            </span>
                          </div>
                        )}

                        {/* Doctor cards */}
                        {msg.triageResult?.suggestedDoctors && msg.triageResult.suggestedDoctors.length > 0 && (
                          <div className="mt-2">
                            <div style={{ fontSize:'0.75rem', color:'#6c757d', marginBottom:'6px', fontWeight:600 }}>
                              <i className="bi bi-person-badge me-1"></i>
                              Bác sĩ gợi ý ({msg.triageResult.suggestedDoctors.length}):
                            </div>
                            {msg.triageResult.suggestedDoctors.map(doctor => (
                              <AiDoctorCard key={doctor.doctorId} doctor={doctor} />
                            ))}
                          </div>
                        )}
                      </div>
                    </div>

                    {/* Quick prompts chỉ hiện sau welcome message */}
                    {index === 0 && (
                      <div className="mt-2 d-flex flex-wrap gap-1" style={{ marginLeft:'36px' }}>
                        {QUICK_PROMPTS.map(qp => (
                          <button key={qp.value} className="btn btn-sm quick-prompt-btn"
                            style={{
                              fontSize:'0.72rem', padding:'4px 10px', borderRadius:'20px',
                              border:'1px solid var(--st-secondary)', color:'var(--st-secondary)',
                              backgroundColor:'white', transition:'all 0.2s',
                            }}
                            onClick={() => handleQuickPrompt(qp.value)}
                            disabled={isLoading}
                          >
                            {qp.label}
                          </button>
                        ))}
                      </div>
                    )}
                  </div>
                )}
              </div>
            ))}

            {/* Typing indicator */}
            {isLoading && (
              <div className="d-flex align-items-start gap-2 mb-2">
                <div className="d-flex align-items-center justify-content-center rounded-circle"
                  style={{ width:'28px', height:'28px', backgroundColor:'var(--st-secondary)', fontSize:'0.85rem', flexShrink:0 }}>
                  🩺
                </div>
                <div style={{
                  padding:'10px 14px', borderRadius:'14px 14px 14px 2px',
                  backgroundColor:'white', border:'1px solid #e9ecef',
                  display:'flex', alignItems:'center', gap:'4px',
                  boxShadow:'0 1px 3px rgba(0,0,0,0.05)',
                }}>
                  <span className="typing-dot"></span>
                  <span className="typing-dot"></span>
                  <span className="typing-dot"></span>
                </div>
              </div>
            )}

            <div ref={messagesEndRef} />
          </div>

          {/* Input */}
          <div style={{
            padding:'10px 12px', backgroundColor:'white',
            borderTop:'1px solid #e9ecef', flexShrink:0,
          }}>
            <div className="d-flex gap-2 align-items-center">
              <input
                ref={inputRef}
                type="text"
                className="form-control chat-input"
                placeholder="Mô tả triệu chứng của bạn..."
                value={inputValue}
                onChange={e => setInputValue(e.target.value)}
                onKeyDown={handleKeyDown}
                disabled={isLoading}
                style={{ borderRadius:'20px', fontSize:'0.85rem', border:'1px solid #dee2e6', padding:'8px 14px' }}
              />
              <button
                className="btn btn-st-secondary d-flex align-items-center justify-content-center flex-shrink-0"
                style={{ width:'38px', height:'38px', borderRadius:'50%', padding:0 }}
                onClick={handleSend}
                disabled={isLoading || !inputValue.trim()}
                title="Gửi"
              >
                {isLoading
                  ? <span className="spinner-border spinner-border-sm" style={{ width:'14px', height:'14px' }}></span>
                  : <i className="bi bi-send-fill" style={{ fontSize:'0.85rem' }}></i>
                }
              </button>
            </div>
            <div style={{ fontSize:'0.65rem', color:'#adb5bd', textAlign:'center', marginTop:'6px' }}>
              Chỉ mang tính tham khảo • Không thay thế chẩn đoán của bác sĩ
            </div>
          </div>
        </div>
      )}
    </>
  );
};
