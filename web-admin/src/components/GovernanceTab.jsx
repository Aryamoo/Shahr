import React, { useState } from 'react';
import { collection, doc, getDocs, query, serverTimestamp, where, writeBatch } from 'firebase/firestore';
import { Trophy, Sparkles, Bell, Check, X, Scale, Megaphone } from 'lucide-react';
import { db } from '../firebase.js';
import {
  PUNISHMENT_LABELS,
  REQUEST_LABELS,
  formatFaNumber,
  randomId,
  sha256Hex,
  pickAuditableWinnerIndex,
  appendGovernanceBundle,
  mapFirestoreError,
} from '../utils/security.js';
import { Badge, EmptyState } from './UiPrimitives.jsx';

export default function GovernanceTab({
  activeVillage,
  events,
  lotteries,
  proposals,
  requests,
  punishments,
  user,
  actorRole,
  notify,
}) {
  const [evForm, setEvForm] = useState({ title: '', category: 'festival', rewardScore: 30, entryFee: 10 });
  const [lotForm, setLotForm] = useState({ title: '', prizeCoins: 200, ticketPrice: 20 });
  const [propForm, setPropForm] = useState({ title: '', description: '', proposalType: 'project' });
  const [notifForm, setNotifForm] = useState({ title: '', body: '' });
  const [busy, setBusy] = useState(false);

  if (!activeVillage) {
    return (
      <EmptyState
        icon={Trophy}
        title="ابتدا یک روستا انتخاب کنید"
        subtitle="برای مدیریت رویدادها، قرعه‌کشی‌ها، درخواست‌ها و اعلان‌های رسمی، از تب روستاها یک روستا برگزینید."
      />
    );
  }

  const vRef = doc(db, 'villages', activeVillage.villageId);
  const roleKey = actorRole === 'mayor' ? 'mayor' : 'leader';

  const handleCreateEvent = async (e) => {
    e.preventDefault();
    if (evForm.title.trim().length < 2) return;
    setBusy(true);
    try {
      const eventId = randomId('vev', 14);
      const batch = writeBatch(db);
      batch.set(doc(collection(vRef, 'events'), eventId), {
        villageId: activeVillage.villageId,
        title: evForm.title.trim().slice(0, 100),
        description: `رویداد رسمی در روستای ${activeVillage.name}`,
        eventCategory: evForm.category,
        rewardCoins: 0,
        rewardScore: Math.max(0, Math.min(2500, Number(evForm.rewardScore || 0))),
        entryFee: Math.max(0, Math.min(10000, Number(evForm.entryFee || 0))),
        status: 'active',
        participantCount: 0,
        createdBy: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'mayor.event_created.v1',
        entityType: 'event',
        entityId: eventId,
        action: 'create_event',
        auditAction: 'event_created',
        reason: `برگزاری رویداد ${evForm.title.trim()}`,
        socialReward: 20,
      });
      await batch.commit();
      setEvForm({ title: '', category: 'festival', rewardScore: 30, entryFee: 10 });
      notify('success', 'رویداد جدید ایجاد شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleCreateLottery = async (e) => {
    e.preventDefault();
    if (lotForm.title.trim().length < 2) return;
    const prize = Math.max(0, Number(lotForm.prizeCoins || 0));
    if (Number(activeVillage.budget || 0) < prize) {
      notify('error', 'بودجه روستا برای این جایزه کافی نیست.');
      return;
    }
    setBusy(true);
    try {
      const lotId = randomId('lot', 14);
      const batch = writeBatch(db);
      batch.set(doc(collection(vRef, 'lotteries'), lotId), {
        villageId: activeVillage.villageId,
        title: lotForm.title.trim().slice(0, 100),
        prizeCoins: prize,
        ticketPrice: Math.max(0, Number(lotForm.ticketPrice || 0)),
        status: 'open',
        ticketCount: 0,
        winnerId: '',
        winnerName: '',
        drawSeed: '',
        createdBy: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'lottery.created.v1',
        entityType: 'lottery',
        entityId: lotId,
        action: 'create_lottery',
        auditAction: 'lottery_created',
        reason: `ایجاد قرعه‌کشی ${lotForm.title.trim()}`,
        socialReward: 10,
      });
      await batch.commit();
      setLotForm({ title: '', prizeCoins: 200, ticketPrice: 20 });
      notify('success', 'قرعه‌کشی شفاف ایجاد شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleDrawLottery = async (lot) => {
    setBusy(true);
    try {
      const snap = await getDocs(
        query(collection(vRef, 'lotteryTickets'), where('lotteryId', '==', lot.id))
      );
      if (snap.empty) {
        notify('error', 'هنوز هیچ بلیتی برای این قرعه‌کشی فروخته نشده است.');
        return;
      }
      const docs = snap.docs;
      const seedRaw = `${activeVillage.villageId}|${lot.id}|${Date.now()}|${docs.length}`;
      const seedHash = (await sha256Hex(seedRaw)).slice(0, 24);
      const idx = await pickAuditableWinnerIndex(seedHash, docs.length);
      const winner = docs[idx].data();
      const winnerId = winner.userId || '';
      const winnerName = winner.userName || 'شهروند';

      const batch = writeBatch(db);
      batch.update(doc(collection(vRef, 'lotteries'), lot.id), {
        status: 'drawn',
        winnerId,
        winnerName,
        drawSeed: seedHash,
        updatedAt: serverTimestamp(),
      });
      batch.update(vRef, {
        budget: Math.max(0, Number(activeVillage.budget || 0) - Number(lot.prizeCoins || 0)),
        stateVersion: Number(activeVillage.stateVersion || 1) + 1,
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'lottery.drawn.v1',
        entityType: 'lottery',
        entityId: lot.id,
        action: 'draw_lottery',
        auditAction: 'lottery_drawn',
        reason: `قرعه‌کشی قابل راستی‌آزمایی با بذر ${seedHash}`,
        details: `برنده: ${winnerName}`,
        rewards: { coins: Number(lot.prizeCoins || 0) },
      });
      await batch.commit();
      notify('success', `برنده قرعه‌کشی: ${winnerName} (کد ممیزی: ${seedHash})`);
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleCreateProposal = async (e) => {
    e.preventDefault();
    if (propForm.title.trim().length < 2) return;
    setBusy(true);
    try {
      const propId = randomId('prp', 14);
      const batch = writeBatch(db);
      batch.set(doc(collection(vRef, 'proposals'), propId), {
        villageId: activeVillage.villageId,
        title: propForm.title.trim().slice(0, 100),
        description: propForm.description.trim().slice(0, 400) || 'همه‌پرسی رسمی روستا',
        proposalType: propForm.proposalType,
        votesYes: 0,
        votesNo: 0,
        status: 'open',
        createdBy: user.uid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'proposal.created.v1',
        entityType: 'proposal',
        entityId: propId,
        action: 'create_proposal',
        auditAction: 'proposal_created',
        reason: propForm.title.trim(),
      });
      await batch.commit();
      setPropForm({ title: '', description: '', proposalType: 'project' });
      notify('success', 'همه‌پرسی جدید ثبت شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleSendBroadcast = async (e) => {
    e.preventDefault();
    if (!notifForm.title.trim() || !notifForm.body.trim()) return;
    setBusy(true);
    try {
      const batch = writeBatch(db);
      const ntfId = randomId('ntf', 14);
      batch.set(doc(collection(vRef, 'notifications'), ntfId), {
        villageId: activeVillage.villageId,
        recipientId: 'all',
        title: notifForm.title.trim().slice(0, 100),
        body: notifForm.body.trim().slice(0, 300),
        category: 'official',
        readFlag: false,
        createdAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'announcement.broadcast.v1',
        entityType: 'notification',
        entityId: ntfId,
        action: 'broadcast_notification',
        auditAction: 'official_broadcast',
        reason: notifForm.title.trim(),
      });
      await batch.commit();
      setNotifForm({ title: '', body: '' });
      notify('success', 'اعلان رسمی برای تمام شهروندان روستا ارسال شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleReviewRequest = async (req, approve) => {
    setBusy(true);
    try {
      const status = approve ? 'approved' : 'rejected';
      const batch = writeBatch(db);
      batch.update(doc(collection(vRef, 'requests'), req.id), {
        status,
        reviewNote: approve ? 'تأیید‌شده از پنل مدیریت کل' : 'رد‌شده از پنل مدیریت کل',
        reviewedBy: user.uid,
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'request.reviewed.v1',
        entityType: 'request',
        entityId: req.id,
        action: status,
        auditAction: 'request_reviewed',
        reason: `${approve ? 'تأیید' : 'رد'} درخواست ${req.requesterName}`,
      });
      await batch.commit();
      notify('success', approve ? 'درخواست تأیید شد.' : 'درخواست رد شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  const handleResolvePunishment = async (pun, status) => {
    setBusy(true);
    try {
      const batch = writeBatch(db);
      batch.update(doc(collection(vRef, 'punishments'), pun.id), {
        status,
        updatedAt: serverTimestamp(),
      });
      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: roleKey,
        eventType: 'punishment.updated.v1',
        entityType: 'punishment',
        entityId: pun.id,
        action: status,
        auditAction: 'punishment_reviewed',
        reason: `تغییر وضعیت پرونده انضباطی ${pun.targetName} به ${status}`,
      });
      await batch.commit();
      notify('success', 'وضعیت پرونده انضباطی به‌روز شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <form onSubmit={handleCreateEvent} className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm flex items-center gap-2"><Sparkles className="w-4 h-4 text-[#C98A18]" /> ایجاد مسابقه یا جشنواره</h3>
          <input className="shahryar-input" placeholder="عنوان رویداد" value={evForm.title} onChange={(e) => setEvForm((f) => ({ ...f, title: e.target.value }))} required />
          <div className="grid grid-cols-3 gap-2">
            <select className="shahryar-input" value={evForm.category} onChange={(e) => setEvForm((f) => ({ ...f, category: e.target.value }))}>
              <option value="festival">جشنواره</option>
              <option value="competition">مسابقه</option>
              <option value="community_quest">مأموریت جمعی</option>
            </select>
            <input type="number" min={0} max={2500} className="shahryar-input" placeholder="امتیاز" value={evForm.rewardScore} onChange={(e) => setEvForm((f) => ({ ...f, rewardScore: e.target.value }))} />
            <input type="number" min={0} max={10000} className="shahryar-input" placeholder="ورودی" value={evForm.entryFee} onChange={(e) => setEvForm((f) => ({ ...f, entryFee: e.target.value }))} />
          </div>
          <button disabled={busy} className="shahryar-btn-primary w-full text-xs">ایجاد رویداد</button>
        </form>

        <form onSubmit={handleCreateLottery} className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm flex items-center gap-2"><Trophy className="w-4 h-4 text-[#147A7E]" /> ایجاد قرعه‌کشی شفاف (SHA-256)</h3>
          <input className="shahryar-input" placeholder="عنوان قرعه‌کشی" value={lotForm.title} onChange={(e) => setLotForm((f) => ({ ...f, title: e.target.value }))} required />
          <div className="grid grid-cols-2 gap-2">
            <input type="number" min={0} className="shahryar-input" placeholder="جایزه سکه" value={lotForm.prizeCoins} onChange={(e) => setLotForm((f) => ({ ...f, prizeCoins: e.target.value }))} />
            <input type="number" min={0} className="shahryar-input" placeholder="قیمت بلیت" value={lotForm.ticketPrice} onChange={(e) => setLotForm((f) => ({ ...f, ticketPrice: e.target.value }))} />
          </div>
          <button disabled={busy} className="shahryar-btn-primary w-full text-xs">ایجاد قرعه‌کشی</button>
        </form>

        <form onSubmit={handleCreateProposal} className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm flex items-center gap-2"><Scale className="w-4 h-4 text-[#3D6E47]" /> ثبت همه‌پرسی جدید</h3>
          <input className="shahryar-input" placeholder="عنوان طرح یا همه‌پرسی" value={propForm.title} onChange={(e) => setPropForm((f) => ({ ...f, title: e.target.value }))} required />
          <div className="grid grid-cols-2 gap-2">
            <select className="shahryar-input" value={propForm.proposalType} onChange={(e) => setPropForm((f) => ({ ...f, proposalType: e.target.value }))}>
              <option value="project">پروژه عمرانی</option>
              <option value="policy">سیاست/قانون</option>
              <option value="mayor_election">انتخاب شهردار</option>
            </select>
            <input className="shahryar-input" placeholder="توضیح کوتاه" value={propForm.description} onChange={(e) => setPropForm((f) => ({ ...f, description: e.target.value }))} />
          </div>
          <button disabled={busy} className="shahryar-btn-primary w-full text-xs">انتشار همه‌پرسی</button>
        </form>

        <form onSubmit={handleSendBroadcast} className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm flex items-center gap-2"><Megaphone className="w-4 h-4 text-[#B85D3B]" /> ارسال اعلان رسمی به همه شهروندان</h3>
          <input className="shahryar-input" placeholder="تیتر اعلان" value={notifForm.title} onChange={(e) => setNotifForm((f) => ({ ...f, title: e.target.value }))} maxLength={100} required />
          <input className="shahryar-input" placeholder="متن اعلان رسمی..." value={notifForm.body} onChange={(e) => setNotifForm((f) => ({ ...f, body: e.target.value }))} maxLength={300} required />
          <button disabled={busy} className="shahryar-btn-primary w-full text-xs flex items-center justify-center gap-1.5"><Bell className="w-3.5 h-3.5" /> ارسال همگانی</button>
        </form>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <div className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm">قرعه‌کشی‌ها ({formatFaNumber(lotteries.length)}) • رویدادها ({formatFaNumber(events.length)}) • نظرسنجی ({formatFaNumber(proposals.length)})</h3>
          {lotteries.length === 0 ? (
            <p className="text-xs text-[#6D5D4E]">قرعه‌کشی فعالی وجود ندارد.</p>
          ) : (
            lotteries.map((l) => (
              <div key={l.id} className="p-3 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] flex items-center justify-between gap-2">
                <div className="min-w-0">
                  <div className="font-bold text-sm truncate">{l.title}</div>
                  <div className="text-xs text-[#6D5D4E]">جایزه: {formatFaNumber(l.prizeCoins)} • بلیت: {formatFaNumber(l.ticketCount)}</div>
                  {l.status === 'drawn' ? <div className="text-[11px] text-[#17361E]">برنده: {l.winnerName} | کد: {l.drawSeed}</div> : null}
                </div>
                {l.status === 'open' ? (
                  <button disabled={busy} onClick={() => handleDrawLottery(l)} className="shahryar-btn-primary text-xs shrink-0">اجرای قرعه</button>
                ) : (
                  <Badge tone="olive">انجام‌شده</Badge>
                )}
              </div>
            ))
          )}
        </div>

        <div className="shahryar-card p-5 space-y-3">
          <h3 className="font-extrabold text-sm">درخواست‌های شهروندان ({formatFaNumber(requests.length)})</h3>
          {requests.length === 0 ? (
            <p className="text-xs text-[#6D5D4E]">درخواستی ثبت نشده است.</p>
          ) : (
            requests.slice(0, 12).map((r) => (
              <div key={r.id} className="p-3 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-xs">{r.requesterName} — {REQUEST_LABELS[r.requestType] || r.requestType}</span>
                  <Badge tone={r.status === 'approved' ? 'olive' : r.status === 'rejected' ? 'danger' : 'gold'}>
                    {r.status === 'approved' ? 'تأیید' : r.status === 'rejected' ? 'رد' : 'در انتظار'}
                  </Badge>
                </div>
                <p className="text-xs text-[#6D5D4E] leading-5">{r.description}</p>
                {r.status === 'pending' ? (
                  <div className="flex gap-2">
                    <button disabled={busy} onClick={() => handleReviewRequest(r, true)} className="shahryar-btn-primary text-xs py-1 px-3 flex items-center gap-1"><Check className="w-3.5 h-3.5" /> تأیید</button>
                    <button disabled={busy} onClick={() => handleReviewRequest(r, false)} className="shahryar-btn-danger text-xs py-1 px-3 flex items-center gap-1"><X className="w-3.5 h-3.5" /> رد</button>
                  </div>
                ) : null}
              </div>
            ))
          )}
        </div>
      </div>

      <div className="shahryar-card p-5 space-y-3">
        <h3 className="font-extrabold text-sm">پرونده‌های انضباطی و اعتراض‌ها ({formatFaNumber(punishments.length)})</h3>
        {punishments.length === 0 ? (
          <p className="text-xs text-[#6D5D4E]">پرونده فعالی ثبت نشده است.</p>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {punishments.slice(0, 12).map((p) => (
              <div key={p.id} className="p-3.5 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-2">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-sm">{p.targetName} — {PUNISHMENT_LABELS[p.punishmentType] || p.punishmentType}</span>
                  <Badge tone={p.status === 'appealed' ? 'terracotta' : p.status === 'active' ? 'danger' : 'olive'}>{p.status}</Badge>
                </div>
                <p className="text-xs text-[#6D5D4E]">دلیل: {p.reason}</p>
                {p.appealText ? <p className="text-xs bg-[#FAEBC8]/60 p-2 rounded-lg text-[#593A03]">اعتراض: {p.appealText}</p> : null}
                {(p.status === 'active' || p.status === 'appealed') ? (
                  <div className="flex gap-2">
                    <button disabled={busy} onClick={() => handleResolvePunishment(p, 'resolved')} className="shahryar-btn-secondary text-xs py-1 px-3">بستن پرونده</button>
                    <button disabled={busy} onClick={() => handleResolvePunishment(p, 'revoked')} className="shahryar-btn-primary text-xs py-1 px-3">لغو مجازات</button>
                  </div>
                ) : null}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
