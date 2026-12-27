import React, { useMemo, useState } from 'react';
import { collection, doc, serverTimestamp, writeBatch } from 'firebase/firestore';
import { Activity, Download, RotateCcw, Camera, FileCheck2, Search } from 'lucide-react';
import { db } from '../firebase.js';
import {
  ROLE_LABELS,
  formatFaDate,
  formatFaNumber,
  randomId,
  replayVillageEvents,
  exportAnonymizedDataset,
  downloadTextFile,
  appendGovernanceBundle,
  mapFirestoreError,
} from '../utils/security.js';
import { Badge, ConfirmReasonModal, EmptyState } from './UiPrimitives.jsx';

export default function AuditMlTab({
  activeVillage,
  citizens,
  eventLog,
  auditLogs,
  snapshots,
  mlExports,
  user,
  actorRole,
  notify,
}) {
  const [roleFilter, setRoleFilter] = useState('all');
  const [prefix, setPrefix] = useState('');
  const [format, setFormat] = useState('jsonl');
  const [replayResult, setReplayResult] = useState(null);
  const [compensateId, setCompensateId] = useState(null);
  const [busy, setBusy] = useState(false);

  const canLeader = actorRole === 'global_admin' || actorRole === 'leader';

  const filteredEvents = useMemo(() => {
    return eventLog.filter((ev) => {
      if (roleFilter !== 'all' && ev.actorRole !== roleFilter) return false;
      if (prefix.trim() && !String(ev.eventType || '').startsWith(prefix.trim())) return false;
      return true;
    });
  }, [eventLog, roleFilter, prefix]);

  if (!activeVillage) {
    return <EmptyState icon={Activity} title="روستایی انتخاب نشده" subtitle="برای بررسی رویدادها، Replay و خروجی دیتاست، ابتدا یک روستا انتخاب کنید." />;
  }

  const vRef = doc(db, 'villages', activeVillage.villageId);

  const handleRunReplay = () => {
    const rep = replayVillageEvents(eventLog, activeVillage);
    setReplayResult(rep);
    notify(rep.parityVerified ? 'success' : 'error', rep.parityVerified ? 'تطابق کامل Replay با وضعیت زنده تأیید شد.' : 'مغایرت یا رویداد تکراری در Replay تشخیص داده شد.');
  };

  const handleCreateSnapshot = async () => {
    setBusy(true);
    try {
      const snapId = `snap_v${activeVillage.stateVersion || 1}_${Date.now() % 100000}`;
      const batch = writeBatch(db);
      const villageCitizens = citizens.filter((c) => c.villageId === activeVillage.villageId);
      batch.set(doc(collection(vRef, 'stateSnapshots'), snapId), {
        villageId: activeVillage.villageId,
        stateVersion: Number(activeVillage.stateVersion || 1),
        createdBy: user.uid,
        season: activeVillage.season,
        weather: activeVillage.weather,
        budget: Number(activeVillage.budget || 0),
        memberCount: Number(activeVillage.memberCount || 0),
        ownedPlotCount: 0,
        totalCoins: villageCitizens.reduce((s, c) => s + Number(c.coins || 0), 0),
        totalScore: villageCitizens.reduce((s, c) => s + Number(c.score || 0), 0),
        createdAt: serverTimestamp(),
      });
      await batch.commit();
      notify('success', 'اسنپ‌شات جدید وضعیت روستا ذخیره شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleExport = async () => {
    setBusy(true);
    try {
      const { content, count, mime } = await exportAnonymizedDataset(eventLog, { roleFilter, prefix, format });
      const filename = `shahryar_${activeVillage.code}_${format === 'csv' ? 'dataset.csv' : 'dataset.jsonl'}`;
      downloadTextFile(filename, content, mime);

      const expId = randomId('exp', 14);
      const batch = writeBatch(db);
      batch.set(doc(collection(vRef, 'mlDatasetExports'), expId), {
        villageId: activeVillage.villageId,
        exportedBy: user.uid,
        format,
        rowCount: count,
        roleFilter: roleFilter.slice(0, 40),
        eventTypeFilter: prefix.trim().slice(0, 80),
        anonymized: true,
        schemaVersion: '1.0',
        createdAt: serverTimestamp(),
      });
      await batch.commit();
      notify('success', `فایل ناشناس‌شده (${formatFaNumber(count)} ردیف) دانلود و در تاریخچه خروجی‌ها ثبت شد.`);
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleCompensate = async (reason) => {
    const originalId = compensateId;
    setCompensateId(null);
    if (!originalId) return;
    setBusy(true);
    try {
      const batch = writeBatch(db);
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: 'leader',
        eventType: 'correction.compensated.v1',
        entityType: 'event',
        entityId: originalId,
        action: 'compensate_event',
        actionParams: { originalEventId: originalId },
        auditAction: 'compensating_event',
        reason,
        causationId: originalId,
        semanticLabel: 'data_correction',
      });
      await batch.commit();
      notify('success', 'رویداد جبرانی بدون حذف تاریخچه ثبت شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="shahryar-card p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-extrabold flex items-center gap-2">
            <Activity className="w-5 h-5 text-[#147A7E]" />
            کنسول بازپخش (Replay)، Snapshot و خروجی دیتاست ML
          </h2>
          {canLeader ? (
            <div className="flex flex-wrap gap-2">
              <button onClick={handleRunReplay} className="shahryar-btn-secondary text-xs flex items-center gap-1.5"><RotateCcw className="w-3.5 h-3.5" /> اجرای Replay</button>
              <button disabled={busy} onClick={handleCreateSnapshot} className="shahryar-btn-secondary text-xs flex items-center gap-1.5"><Camera className="w-3.5 h-3.5" /> ثبت Snapshot</button>
            </div>
          ) : null}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
          <div className="relative md:col-span-2">
            <Search className="w-4 h-4 text-[#6D5D4E] absolute right-3 top-3" />
            <input className="shahryar-input pr-9" placeholder="فیلتر پیشوند eventType (مثلاً plot.)" value={prefix} onChange={(e) => setPrefix(e.target.value)} />
          </div>
          <select className="shahryar-input" value={roleFilter} onChange={(e) => setRoleFilter(e.target.value)}>
            <option value="all">همه نقش‌ها</option>
            <option value="citizen">شهروند</option>
            <option value="mayor">شهردار</option>
            <option value="leader">رهبر</option>
          </select>
          <div className="flex gap-2">
            <select className="shahryar-input w-24" value={format} onChange={(e) => setFormat(e.target.value)}>
              <option value="jsonl">JSONL</option>
              <option value="csv">CSV</option>
            </select>
            <button disabled={busy || !canLeader} onClick={handleExport} className="shahryar-btn-primary text-xs flex-1 flex items-center justify-center gap-1">
              <Download className="w-3.5 h-3.5" /> خروجی
            </button>
          </div>
        </div>

        {replayResult ? (
          <div className={`p-4 rounded-2xl border text-sm flex flex-wrap items-center gap-4 ${replayResult.parityVerified ? 'bg-[#DCEDDF] border-[#3D6E47]/40 text-[#17361E]' : 'bg-[#F6D8D8] border-[#A33232]/40 text-[#4D1111]'}`}>
            <FileCheck2 className="w-5 h-5 shrink-0" />
            <span>رویداد بررسی‌شده: <strong>{formatFaNumber(replayResult.eventsProcessed)}</strong></span>
            <span>تکراری: <strong>{formatFaNumber(replayResult.duplicates)}</strong></span>
            <span>جبرانی: <strong>{formatFaNumber(replayResult.compensatingCount)}</strong></span>
            <span>بازیگران یکتا: <strong>{formatFaNumber(replayResult.uniqueActors)}</strong></span>
            <Badge tone={replayResult.parityVerified ? 'olive' : 'danger'}>{replayResult.parityVerified ? 'تطابق تأیید شد' : 'نیاز به بررسی'}</Badge>
          </div>
        ) : null}

        <div className="text-xs text-[#6D5D4E] flex flex-wrap gap-4">
          <span>اسنپ‌شات‌ها: <strong>{formatFaNumber(snapshots.length)}</strong></span>
          <span>خروجی‌های قبلی ML: <strong>{formatFaNumber(mlExports.length)}</strong></span>
          <span>تمام شناسه‌ها در خروجی با <code>SHA-256</code> ناشناس‌سازی می‌شوند و هیچ PII استخراج نمی‌شود.</span>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <div className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm">رویدادهای ثبت‌شده ({formatFaNumber(filteredEvents.length)})</h3>
          <div className="space-y-2 max-h-[420px] overflow-y-auto pl-1">
            {filteredEvents.slice(0, 60).map((ev) => (
              <div key={ev.eventId} className="p-3 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] text-xs space-y-1">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold font-mono text-[#147A7E]" dir="ltr">{ev.eventType}</span>
                  <Badge tone={ev.source === 'admin_panel' ? 'gold' : 'neutral'}>{ROLE_LABELS[ev.actorRole] || ev.actorRole}</Badge>
                </div>
                <div className="text-[#6D5D4E] flex justify-between gap-2">
                  <span>{ev.action} • {ev.semanticLabel}</span>
                  <span>{formatFaDate(ev.occurredAt)}</span>
                </div>
                {canLeader ? (
                  <button onClick={() => setCompensateId(ev.eventId)} className="text-[11px] font-semibold text-[#B85D3B] hover:underline pt-1">
                    ثبت رویداد جبرانی (بدون حذف)
                  </button>
                ) : null}
              </div>
            ))}
          </div>
        </div>

        <div className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm">لاگ ممیزی عملیات حساس ({formatFaNumber(auditLogs.length)})</h3>
          <div className="space-y-2 max-h-[420px] overflow-y-auto pl-1">
            {auditLogs.slice(0, 60).map((a) => (
              <div key={a.id} className="p-3 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] text-xs space-y-1">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-[#2B2118]">{a.action}</span>
                  <Badge tone={a.twoFactorConfirmed ? 'olive' : 'neutral'}>{a.twoFactorConfirmed ? 'تأیید دومرحله‌ای' : 'عادی'}</Badge>
                </div>
                <div className="text-[#6D5D4E]">دلیل: {a.reason}</div>
                {a.details ? <div className="text-[11px] text-[#6D5D4E]">{a.details}</div> : null}
                <div className="text-[11px] text-[#6D5D4E] flex justify-between">
                  <span dir="ltr" className="font-mono">{String(a.actorId || '').slice(0, 14)}</span>
                  <span>{formatFaDate(a.createdAt)}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      <ConfirmReasonModal
        open={Boolean(compensateId)}
        title="ثبت رویداد جبرانی (Event-Sourced)"
        description={`رویداد اصلی (${compensateId || ''}) هرگز حذف نمی‌شود و یک رویداد اصلاحی جدید در EventLog ثبت می‌گردد.`}
        onCancel={() => setCompensateId(null)}
        onConfirm={handleCompensate}
      />
    </div>
  );
}
