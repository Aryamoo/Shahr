import React, { useEffect, useState } from 'react';
import { doc, getDoc, serverTimestamp, setDoc } from 'firebase/firestore';
import { ShieldCheck, Plus, Trash2, Lock, CheckCircle2, AlertTriangle } from 'lucide-react';
import { db, appCheckActive, ROOT_ADMIN_EMAIL, FIRESTORE_DATABASE_ID } from '../firebase.js';
import { mapFirestoreError } from '../utils/security.js';
import { Badge } from './UiPrimitives.jsx';

export default function AdminsTab({ user, isRootAdmin, notify }) {
  const [adminEmails, setAdminEmails] = useState([]);
  const [adminUids, setAdminUids] = useState([]);
  const [newEmail, setNewEmail] = useState('');
  const [newUid, setNewUid] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const snap = await getDoc(doc(db, 'systemConfig', 'admins'));
        if (active && snap.exists()) {
          const data = snap.data();
          setAdminEmails(Array.isArray(data.adminEmails) ? data.adminEmails : []);
          setAdminUids(Array.isArray(data.adminUids) ? data.adminUids : []);
        }
      } catch (err) {
        if (active) notify('error', mapFirestoreError(err));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, []);

  const persist = async (emails, uids) => {
    setSaving(true);
    try {
      await setDoc(doc(db, 'systemConfig', 'admins'), {
        adminEmails: emails.slice(0, 25),
        adminUids: uids.slice(0, 25),
        updatedBy: user.uid,
        updatedAt: serverTimestamp(),
      });
      setAdminEmails(emails);
      setAdminUids(uids);
      notify('success', 'لیست سفید مدیران کل با موفقیت به‌روزرسانی شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setSaving(false);
    }
  };

  const addEmail = (e) => {
    e.preventDefault();
    const clean = newEmail.trim().toLowerCase();
    if (!clean.includes('@') || adminEmails.includes(clean)) return;
    setNewEmail('');
    persist([...adminEmails, clean], adminUids);
  };

  const addUid = (e) => {
    e.preventDefault();
    const clean = newUid.trim();
    if (clean.length < 4 || adminUids.includes(clean)) return;
    setNewUid('');
    persist(adminEmails, [...adminUids, clean]);
  };

  return (
    <div className="space-y-6">
      <div className="shahryar-card p-5 space-y-4">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <h2 className="text-base font-extrabold flex items-center gap-2">
            <ShieldCheck className="w-5 h-5 text-[#147A7E]" />
            وضعیت امنیت و Firebase App Check
          </h2>
          <Badge tone={appCheckActive ? 'olive' : 'gold'}>
            {appCheckActive ? 'App Check وب فعال است' : 'کلید reCAPTCHA وب تنظیم نشده'}
          </Badge>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
          <div className="p-3.5 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] flex items-start gap-2.5">
            <CheckCircle2 className="w-4 h-4 text-[#3D6E47] shrink-0 mt-0.5" />
            <div>
              <div className="font-bold text-[#2B2118]">قوانین سخت‌گیرانه Firestore مستقر</div>
              <div className="text-[#6D5D4E] mt-1 leading-5">سقف تغییرات سکه/امتیاز، قفل جابه‌جایی روستا، اتصال اتمیک جمعیت و خرید زمین، جلوگیری از جعل نقش و اعلان جعلی و جداسازی PII فعال است.</div>
            </div>
          </div>
          <div className="p-3.5 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] flex items-start gap-2.5">
            {appCheckActive ? <CheckCircle2 className="w-4 h-4 text-[#3D6E47] shrink-0 mt-0.5" /> : <AlertTriangle className="w-4 h-4 text-[#C98A18] shrink-0 mt-0.5" />}
            <div>
              <div className="font-bold text-[#2B2118]">تکمیل Enforcement در Firebase Console</div>
              <div className="text-[#6D5D4E] mt-1 leading-5">دیتابیس: <code className="text-[11px]">{FIRESTORE_DATABASE_ID}</code> — پس از ثبت توکن Debug اندروید و کلید reCAPTCHA وب، حالت Enforce را در کنسول روشن کنید.</div>
            </div>
          </div>
        </div>
      </div>

      <div className="shahryar-card p-5 space-y-5">
        <div className="flex items-center justify-between flex-wrap gap-2">
          <div>
            <h2 className="text-base font-extrabold flex items-center gap-2">
              <Lock className="w-5 h-5 text-[#B85D3B]" />
              لیست سفید مدیران کل (systemConfig/admins)
            </h2>
            <p className="text-xs text-[#6D5D4E] mt-1">مدیر ریشه ثابت: <strong dir="ltr">{ROOT_ADMIN_EMAIL}</strong> (تنها حساب مجاز به ویرایش این لیست).</p>
          </div>
        </div>

        {loading ? (
          <p className="text-xs text-[#6D5D4E]">در حال بارگذاری لیست مدیران...</p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
            <div className="space-y-3">
              <h3 className="text-sm font-bold">ایمیل‌های مجاز (Google تأییدشده)</h3>
              <form onSubmit={addEmail} className="flex gap-2">
                <input
                  type="email"
                  dir="ltr"
                  className="shahryar-input"
                  placeholder="admin@example.com"
                  value={newEmail}
                  onChange={(e) => setNewEmail(e.target.value)}
                  disabled={!isRootAdmin || saving}
                />
                <button disabled={!isRootAdmin || saving} className="shahryar-btn-primary shrink-0 px-3"><Plus className="w-4 h-4" /></button>
              </form>
              <div className="space-y-2">
                {adminEmails.length === 0 ? <p className="text-xs text-[#6D5D4E]">ایمیل دیگری اضافه نشده است.</p> : adminEmails.map((em) => (
                  <div key={em} className="p-2.5 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] flex items-center justify-between text-xs">
                    <span dir="ltr" className="font-mono">{em}</span>
                    {isRootAdmin ? (
                      <button disabled={saving} onClick={() => persist(adminEmails.filter((x) => x !== em), adminUids)} className="text-[#A33232] p-1"><Trash2 className="w-4 h-4" /></button>
                    ) : null}
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-3">
              <h3 className="text-sm font-bold">UIDهای مجاز</h3>
              <form onSubmit={addUid} className="flex gap-2">
                <input
                  dir="ltr"
                  className="shahryar-input"
                  placeholder="Firebase Auth UID"
                  value={newUid}
                  onChange={(e) => setNewUid(e.target.value)}
                  disabled={!isRootAdmin || saving}
                />
                <button disabled={!isRootAdmin || saving} className="shahryar-btn-primary shrink-0 px-3"><Plus className="w-4 h-4" /></button>
              </form>
              <div className="space-y-2">
                {adminUids.length === 0 ? <p className="text-xs text-[#6D5D4E]">UID دیگری اضافه نشده است.</p> : adminUids.map((id) => (
                  <div key={id} className="p-2.5 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] flex items-center justify-between text-xs">
                    <span dir="ltr" className="font-mono">{id}</span>
                    {isRootAdmin ? (
                      <button disabled={saving} onClick={() => persist(adminEmails, adminUids.filter((x) => x !== id))} className="text-[#A33232] p-1"><Trash2 className="w-4 h-4" /></button>
                    ) : null}
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
