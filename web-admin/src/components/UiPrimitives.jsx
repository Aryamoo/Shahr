import React, { useState } from 'react';
import { ShieldAlert, CheckCircle2, XCircle, X, KeyRound, Lock } from 'lucide-react';

export function MetricCard({ icon: Icon, label, value, tone = 'primary', sub }) {
  const tones = {
    primary: 'bg-[#D4EFEF] text-[#08393B]',
    secondary: 'bg-[#F6E0D6] text-[#5A2512]',
    gold: 'bg-[#FAEBC8] text-[#593A03]',
    olive: 'bg-[#DCEDDF] text-[#17361E]',
    danger: 'bg-[#F6D8D8] text-[#4D1111]',
  };
  return (
    <div className="shahryar-card p-4 flex items-center gap-3.5">
      <div className={`w-12 h-12 rounded-2xl flex items-center justify-center shrink-0 ${tones[tone] || tones.primary}`}>
        <Icon className="w-6 h-6" />
      </div>
      <div className="min-w-0">
        <div className="text-xs font-medium text-[#6D5D4E] truncate">{label}</div>
        <div className="text-xl font-extrabold text-[#2B2118] mt-0.5">{value}</div>
        {sub ? <div className="text-[11px] text-[#6D5D4E] mt-0.5 truncate">{sub}</div> : null}
      </div>
    </div>
  );
}

export function Badge({ children, tone = 'neutral' }) {
  const cls = {
    neutral: 'bg-[#F0E6D6] text-[#2B2118]',
    primary: 'bg-[#D4EFEF] text-[#08393B]',
    gold: 'bg-[#FAEBC8] text-[#593A03]',
    olive: 'bg-[#DCEDDF] text-[#17361E]',
    danger: 'bg-[#F6D8D8] text-[#4D1111]',
    terracotta: 'bg-[#F6E0D6] text-[#5A2512]',
  };
  return (
    <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold ${cls[tone] || cls.neutral}`}>
      {children}
    </span>
  );
}

export function ToastBanner({ toast, onClose }) {
  if (!toast) return null;
  const isError = toast.type === 'error';
  return (
    <div
      role="status"
      className={`fixed bottom-5 left-5 right-5 md:right-auto md:max-w-md z-50 rounded-2xl border p-4 shadow-lg flex items-start gap-3 ${
        isError
          ? 'bg-[#F6D8D8] border-[#A33232]/40 text-[#4D1111]'
          : 'bg-[#DCEDDF] border-[#3D6E47]/40 text-[#17361E]'
      }`}
    >
      {isError ? <XCircle className="w-5 h-5 shrink-0 mt-0.5" /> : <CheckCircle2 className="w-5 h-5 shrink-0 mt-0.5" />}
      <div className="text-sm font-medium flex-1 leading-6">{toast.message}</div>
      <button onClick={onClose} className="p-1 rounded-lg hover:bg-black/5" aria-label="بستن پیام">
        <X className="w-4 h-4" />
      </button>
    </div>
  );
}

export function EmptyState({ icon: Icon, title, subtitle }) {
  return (
    <div className="shahryar-card p-10 text-center flex flex-col items-center gap-3">
      <div className="w-14 h-14 rounded-2xl bg-[#F0E6D6] text-[#6D5D4E] flex items-center justify-center">
        <Icon className="w-7 h-7" />
      </div>
      <h3 className="text-base font-bold text-[#2B2118]">{title}</h3>
      <p className="text-sm text-[#6D5D4E] max-w-md leading-6">{subtitle}</p>
    </div>
  );
}

export function ConfirmReasonModal({ open, title, description, danger = false, confirmLabel = 'تأیید و ثبت در AuditLog', onCancel, onConfirm }) {
  const [reason, setReason] = useState('');
  const [checked, setChecked] = useState(false);

  if (!open) return null;

  const canSubmit = reason.trim().length >= 3 && checked;

  const handleSubmit = (e) => {
    e.preventDefault();
    if (!canSubmit) return;
    onConfirm(reason.trim());
    setReason('');
    setChecked(false);
  };

  return (
    <div className="fixed inset-0 z-50 bg-[#2B2118]/50 backdrop-blur-xs flex items-center justify-center p-4">
      <form onSubmit={handleSubmit} className="shahryar-card w-full max-w-md p-6 space-y-4">
        <div className="flex items-start gap-3">
          <div className={`w-10 h-10 rounded-xl flex items-center justify-center shrink-0 ${danger ? 'bg-[#F6D8D8] text-[#A33232]' : 'bg-[#FAEBC8] text-[#593A03]'}`}>
            <ShieldAlert className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-base font-bold text-[#2B2118]">{title}</h3>
            <p className="text-xs text-[#6D5D4E] mt-1 leading-5">{description}</p>
          </div>
        </div>

        <label className="block space-y-1.5">
          <span className="text-xs font-semibold text-[#2B2118]">دلیل انجام عملیات (اجباری — ذخیره در لاگ ممیزی)</span>
          <textarea
            className="shahryar-input min-h-[84px]"
            placeholder="مثال: اصلاح خطای اقتصادی طبق بررسی درخواست شهروند..."
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            maxLength={300}
            required
          />
        </label>

        <label className="flex items-center gap-2.5 text-xs text-[#2B2118] cursor-pointer select-none bg-[#FAF4EA] p-3 rounded-xl border border-[#D5C3AA]">
          <input
            type="checkbox"
            checked={checked}
            onChange={(e) => setChecked(e.target.checked)}
            className="w-4 h-4 accent-[#147A7E]"
          />
          <span>تأیید دومرحله‌ای: مسئولیت این تغییر دائمی را می‌پذیرم.</span>
        </label>

        <div className="flex items-center justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={() => {
              setReason('');
              setChecked(false);
              onCancel();
            }}
            className="shahryar-btn-secondary"
          >
            انصراف
          </button>
          <button
            type="submit"
            disabled={!canSubmit}
            className={danger ? 'shahryar-btn-danger' : 'shahryar-btn-primary'}
          >
            {confirmLabel}
          </button>
        </div>
      </form>
    </div>
  );
}

export function ConfigMissingView() {
  return (
    <div className="min-h-screen flex items-center justify-center p-6 bg-[#FAF4EA]">
      <div className="shahryar-card max-w-lg w-full p-8 space-y-4">
        <div className="w-14 h-14 rounded-2xl bg-[#FAEBC8] text-[#593A03] flex items-center justify-center">
          <KeyRound className="w-7 h-7" />
        </div>
        <h1 className="text-xl font-extrabold text-[#2B2118]">تنظیمات اتصال Firebase Web هنوز وارد نشده</h1>
        <p className="text-sm text-[#6D5D4E] leading-7">
          برای اتصال پنل مدیریت کل به دیتابیس زنده «شهریار»، فایل <code className="bg-[#F0E6D6] px-1.5 py-0.5 rounded text-xs">.env</code> را از روی <code className="bg-[#F0E6D6] px-1.5 py-0.5 rounded text-xs">web-admin/.env.example</code> بسازید و یا مقادیر عمومی وب Firebase را در GitHub Secrets وارد کنید.
        </p>
        <div className="bg-[#FAF4EA] border border-[#D5C3AA] rounded-xl p-4 text-xs leading-6 text-[#2B2118] font-mono text-left" dir="ltr">
          <div>VITE_FIREBASE_API_KEY=...</div>
          <div>VITE_FIREBASE_AUTH_DOMAIN=...</div>
          <div>VITE_FIREBASE_PROJECT_ID=trusty-banner-458413-s8</div>
          <div>VITE_FIREBASE_APP_ID=...</div>
          <div>VITE_FIRESTORE_DATABASE_ID=ai-studio-android-0b55a18f-65ed-45c0-bbf9-472463099f20</div>
          <div>VITE_FIREBASE_APPCHECK_SITE_KEY=...</div>
        </div>
      </div>
    </div>
  );
}

export function AccessDeniedView({ email, onSignOut }) {
  return (
    <div className="min-h-screen flex items-center justify-center p-6 bg-[#FAF4EA]">
      <div className="shahryar-card max-w-md w-full p-8 text-center space-y-4">
        <div className="w-14 h-14 rounded-2xl bg-[#F6D8D8] text-[#A33232] flex items-center justify-center mx-auto">
          <Lock className="w-7 h-7" />
        </div>
        <h1 className="text-xl font-extrabold text-[#2B2118]">دسترسی مدیریتی تأیید نشد</h1>
        <p className="text-sm text-[#6D5D4E] leading-7">
          حساب <span className="font-bold text-[#2B2118]">{email || 'ناشناس'}</span> در فهرست مدیران کل یا رهبران روستاهای شهریار قرار ندارد (یا ایمیل آن تأیید نشده است).
        </p>
        <button onClick={onSignOut} className="shahryar-btn-primary w-full">
          خروج و ورود با حساب دیگر
        </button>
      </div>
    </div>
  );
}
