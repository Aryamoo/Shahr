import React, { useMemo, useState } from 'react';
import { doc, collection, serverTimestamp, writeBatch } from 'firebase/firestore';
import { Users, Search, Gift, Shield, Ban, RotateCcw, Pencil } from 'lucide-react';
import { db } from '../firebase.js';
import {
  ROLE_LABELS,
  STATUS_LABELS,
  formatFaNumber,
  randomId,
  appendGovernanceBundle,
  mapFirestoreError,
} from '../utils/security.js';
import { Badge, ConfirmReasonModal, EmptyState } from './UiPrimitives.jsx';

export default function CitizensTab({ citizens, activeVillage, user, actorRole, notify }) {
  const [queryText, setQueryText] = useState('');
  const [roleFilter, setRoleFilter] = useState('all');
  const [statusFilter, setStatusFilter] = useState('all');
  const [scopeAll, setScopeAll] = useState(actorRole === 'global_admin');

  const [selected, setSelected] = useState(null);
  const [grantCoins, setGrantCoins] = useState(100);
  const [grantScore, setGrantScore] = useState(20);
  const [editDisplayName, setEditDisplayName] = useState('');
  const [fineCoins, setFineCoins] = useState(25);
  const [muteHours, setMuteHours] = useState(24);
  const [pendingAction, setPendingAction] = useState(null);

  const canLeaderAction = actorRole === 'global_admin' || actorRole === 'leader';

  const filtered = useMemo(() => {
    const q = queryText.trim().toLowerCase();
    return citizens.filter((c) => {
      if (!scopeAll && activeVillage && c.villageId !== activeVillage.villageId) return false;
      if (roleFilter !== 'all' && c.role !== roleFilter) return false;
      if (statusFilter !== 'all' && c.accountStatus !== statusFilter) return false;
      if (q) {
        const hay = `${c.displayName || ''} ${c.userId || ''} ${c.villageId || ''}`.toLowerCase();
        return hay.includes(q);
      }
      return true;
    });
  }, [citizens, scopeAll, activeVillage, roleFilter, statusFilter, queryText]);

  const executePending = async (reason) => {
    const action = pendingAction;
    setPendingAction(null);
    if (!action || !action.target) return;
    const target = action.target;
    const villageId = target.villageId || activeVillage?.villageId;
    if (!villageId) {
      notify('error', 'ابتدا یک روستا برای این عملیات انتخاب کنید.');
      return;
    }

    try {
      const batch = writeBatch(db);
      const uRef = doc(db, 'users', target.userId);
      const vRef = doc(db, 'villages', villageId);

      if (action.type === 'rename') {
        const cleanName = action.name.trim().slice(0, 60);
        if (cleanName.length < 2) {
          notify('error', 'نام نمایشی جدید حداقل ۲ حرف باشد.');
          return;
        }
        batch.update(uRef, { displayName: cleanName, updatedAt: serverTimestamp() });
        appendGovernanceBundle(batch, db, {
          villageId,
          actorId: user.uid,
          actorRole: 'leader',
          eventType: 'leader.display_name_updated.v1',
          entityType: 'user',
          entityId: target.userId,
          action: 'rename_user',
          stateBefore: { displayName: target.displayName },
          stateAfter: { displayName: cleanName },
          auditAction: 'user_renamed',
          reason,
          details: `تغییر نام از ${target.displayName} به ${cleanName}`,
        });
      }

      if (action.type === 'grant') {
        const cAdd = Math.max(-100000, Math.min(1000000, Math.round(Number(action.coins || 0))));
        const sAdd = Math.max(-100000, Math.min(1000000, Math.round(Number(action.score || 0))));
        const nextCoins = Math.max(0, Number(target.coins || 0) + cAdd);
        const nextScore = Math.max(0, Number(target.score || 0) + sAdd);
        const idemKey = randomId('grant', 14);

        batch.update(uRef, { coins: nextCoins, score: nextScore, updatedAt: serverTimestamp() });
        batch.set(doc(collection(vRef, 'ledgerEntries'), idemKey), {
          villageId,
          idempotencyKey: idemKey,
          actorId: user.uid,
          targetUserId: target.userId,
          entryType: 'leader_grant',
          coinsDelta: cAdd,
          scoreDelta: sAdd,
          budgetDelta: 0,
          reason: `اعطای پنل کل: ${reason}`.slice(0, 300),
          correlationId: idemKey,
          createdAt: serverTimestamp(),
        });
        appendGovernanceBundle(batch, db, {
          villageId,
          actorId: user.uid,
          actorRole: 'leader',
          eventType: 'leader.grant.v1',
          entityType: 'user',
          entityId: target.userId,
          action: 'grant_resources',
          rewards: { coins: cAdd, score: sAdd },
          stateBefore: { coins: target.coins, score: target.score },
          stateAfter: { coins: nextCoins, score: nextScore },
          auditAction: 'leader_grant',
          reason,
          details: `سکه: ${cAdd >= 0 ? '+' : ''}${cAdd} | امتیاز: ${sAdd >= 0 ? '+' : ''}${sAdd}`,
          economicReward: cAdd * 0.1,
          growthReward: sAdd * 0.2,
          correlationId: idemKey,
        });
        batch.set(doc(collection(vRef, 'notifications'), randomId('ntf', 14)), {
          villageId,
          recipientId: target.userId,
          title: 'هدیه مدیریت کل شهریار',
          body: `${cAdd >= 0 ? '+' : ''}${cAdd} سکه و ${sAdd >= 0 ? '+' : ''}${sAdd} امتیاز. دلیل: ${reason}`.slice(0, 300),
          category: 'reward',
          readFlag: false,
          createdAt: serverTimestamp(),
        });
      }

      if (action.type === 'toggle_mayor') {
        const appoint = target.role !== 'mayor';
        const newRole = appoint ? 'mayor' : 'citizen';
        batch.update(uRef, { role: newRole, updatedAt: serverTimestamp() });
        if (activeVillage && activeVillage.villageId === villageId) {
          batch.update(vRef, {
            mayorId: appoint ? target.userId : '',
            stateVersion: Number(activeVillage.stateVersion || 1) + 1,
            updatedAt: serverTimestamp(),
          });
        }
        batch.set(doc(collection(vRef, 'roleAssignments'), randomId('ra', 14)), {
          villageId,
          targetUserId: target.userId,
          previousRole: target.role,
          newRole,
          assignedBy: user.uid,
          reason: reason.slice(0, 300),
          twoFactorConfirmed: true,
          createdAt: serverTimestamp(),
        });
        appendGovernanceBundle(batch, db, {
          villageId,
          actorId: user.uid,
          actorRole: 'leader',
          eventType: appoint ? 'leader.mayor_appointed.v1' : 'leader.mayor_dismissed.v1',
          entityType: 'user',
          entityId: target.userId,
          action: appoint ? 'appoint_mayor' : 'dismiss_mayor',
          stateBefore: { role: target.role },
          stateAfter: { role: newRole },
          auditAction: appoint ? 'mayor_appointed' : 'mayor_dismissed',
          reason,
          details: `تغییر نقش ${target.displayName} به ${ROLE_LABELS[newRole]}`,
          socialReward: 15,
        });
      }

      if (action.type === 'punish') {
        const punId = randomId('pun', 14);
        const fine = action.punishmentType === 'fine' ? Math.max(0, Math.min(100000, Math.round(Number(action.fine || 0)))) : 0;
        const hrs = action.punishmentType === 'temp_mute' ? Math.max(1, Math.min(8760, Math.round(Number(action.hours || 24)))) : 0;

        batch.set(doc(collection(vRef, 'punishments'), punId), {
          villageId,
          targetUserId: target.userId,
          targetName: (target.displayName || 'شهروند').slice(0, 60),
          issuedBy: user.uid,
          issuedByRole: canLeaderAction ? 'leader' : 'mayor',
          punishmentType: action.punishmentType,
          durationHours: hrs,
          fineCoins: fine,
          reason: reason.slice(0, 300),
          appealText: '',
          status: 'active',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });

        if (action.punishmentType === 'fine') {
          batch.update(uRef, { coins: Math.max(0, Number(target.coins || 0) - fine), updatedAt: serverTimestamp() });
        } else if (action.punishmentType === 'temp_mute') {
          batch.update(uRef, {
            accountStatus: 'muted',
            mutedUntilMs: Date.now() + hrs * 3600000,
            updatedAt: serverTimestamp(),
          });
        } else if (action.punishmentType === 'permanent_ban') {
          batch.update(uRef, { accountStatus: 'banned', updatedAt: serverTimestamp() });
        }

        appendGovernanceBundle(batch, db, {
          villageId,
          actorId: user.uid,
          actorRole: canLeaderAction ? 'leader' : 'mayor',
          eventType: 'punishment.issued.v1',
          entityType: 'punishment',
          entityId: punId,
          action: action.punishmentType,
          cost: { coins: fine },
          auditAction: 'punishment_issued',
          reason,
          details: `هدف: ${target.displayName} | نوع: ${action.punishmentType}`,
          socialReward: -10,
        });
      }

      if (action.type === 'restore') {
        batch.update(uRef, { accountStatus: 'active', mutedUntilMs: 0, updatedAt: serverTimestamp() });
        appendGovernanceBundle(batch, db, {
          villageId,
          actorId: user.uid,
          actorRole: 'leader',
          eventType: 'leader.account_restored.v1',
          entityType: 'user',
          entityId: target.userId,
          action: 'restore_account',
          stateBefore: { accountStatus: target.accountStatus },
          stateAfter: { accountStatus: 'active' },
          auditAction: 'account_restored',
          reason,
          details: `بازگردانی حساب ${target.displayName}`,
          socialReward: 8,
        });
      }

      await batch.commit();
      notify('success', 'عملیات روی کاربر با موفقیت اجرا و در دفتر ممیزی ثبت شد.');
      setSelected(null);
    } catch (err) {
      notify('error', mapFirestoreError(err));
    }
  };

  return (
    <div className="space-y-5">
      <div className="shahryar-card p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-base font-extrabold flex items-center gap-2">
            <Users className="w-5 h-5 text-[#147A7E]" />
            مدیریت شهروندان و نقش‌ها ({formatFaNumber(filtered.length)})
          </h2>
          {actorRole === 'global_admin' ? (
            <label className="flex items-center gap-2 text-xs font-semibold text-[#2B2118] cursor-pointer">
              <input type="checkbox" checked={scopeAll} onChange={(e) => setScopeAll(e.target.checked)} className="accent-[#147A7E]" />
              نمایش کاربران همه روستاها
            </label>
          ) : null}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
          <div className="relative">
            <Search className="w-4 h-4 text-[#6D5D4E] absolute right-3 top-3" />
            <input
              className="shahryar-input pr-9"
              placeholder="جست‌وجوی نام نمایشی یا UID..."
              value={queryText}
              onChange={(e) => setQueryText(e.target.value)}
            />
          </div>
          <select className="shahryar-input" value={roleFilter} onChange={(e) => setRoleFilter(e.target.value)}>
            <option value="all">همه نقش‌ها</option>
            <option value="citizen">شهروند</option>
            <option value="mayor">شهردار</option>
            <option value="leader">رهبر</option>
          </select>
          <select className="shahryar-input" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="all">همه وضعیت‌ها</option>
            <option value="active">فعال</option>
            <option value="muted">سکوت موقت</option>
            <option value="banned">مسدود دائم</option>
          </select>
        </div>

        {filtered.length === 0 ? (
          <EmptyState icon={Users} title="کاربری با این فیلتر یافت نشد" subtitle="فیلترهای جست‌وجو یا روستای فعال را تغییر دهید." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-xs text-[#6D5D4E] border-b border-[#D5C3AA]">
                  <th className="py-2.5 px-2 text-right">نام نمایشی</th>
                  <th className="py-2.5 px-2 text-right">نقش</th>
                  <th className="py-2.5 px-2 text-right">وضعیت</th>
                  <th className="py-2.5 px-2 text-right">سکه</th>
                  <th className="py-2.5 px-2 text-right">امتیاز</th>
                  <th className="py-2.5 px-2 text-right">خانه</th>
                  <th className="py-2.5 px-2 text-right">اقدام</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map((c) => (
                  <tr key={c.userId} className="border-b border-[#D5C3AA]/50 hover:bg-[#FAF4EA]/60">
                    <td className="py-3 px-2">
                      <div className="font-bold text-[#2B2118]">{c.displayName}</div>
                      <div className="text-[11px] text-[#6D5D4E] font-mono" dir="ltr">{c.userId.slice(0, 14)}…</div>
                    </td>
                    <td className="py-3 px-2">
                      <Badge tone={c.role === 'leader' ? 'gold' : c.role === 'mayor' ? 'primary' : 'neutral'}>
                        {ROLE_LABELS[c.role] || c.role}
                      </Badge>
                    </td>
                    <td className="py-3 px-2">
                      <Badge tone={c.accountStatus === 'active' ? 'olive' : c.accountStatus === 'muted' ? 'terracotta' : 'danger'}>
                        {STATUS_LABELS[c.accountStatus] || c.accountStatus}
                      </Badge>
                    </td>
                    <td className="py-3 px-2 font-semibold">{formatFaNumber(c.coins)}</td>
                    <td className="py-3 px-2 font-semibold">{formatFaNumber(c.score)}</td>
                    <td className="py-3 px-2">{formatFaNumber(c.houseLevel)}</td>
                    <td className="py-3 px-2">
                      <button
                        onClick={() => {
                          setSelected(c);
                          setEditDisplayName(c.displayName || '');
                        }}
                        className="shahryar-btn-secondary text-xs py-1.5 px-3"
                      >
                        مدیریت
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {selected ? (
        <div className="shahryar-card p-5 space-y-5 border-[#147A7E]/50">
          <div className="flex items-center justify-between gap-3">
            <div>
              <h3 className="text-base font-extrabold text-[#2B2118]">مدیریت کاربر: {selected.displayName}</h3>
              <p className="text-xs text-[#6D5D4E] mt-0.5">شناسه: {selected.userId} • روستا: {selected.villageId || 'بدون روستا'}</p>
            </div>
            <button onClick={() => setSelected(null)} className="shahryar-btn-secondary text-xs">بستن</button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {canLeaderAction ? (
              <div className="p-4 rounded-2xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-3">
                <div className="text-sm font-bold flex items-center gap-2"><Pencil className="w-4 h-4 text-[#147A7E]" /> ویرایش نام نمایشی</div>
                <input className="shahryar-input" value={editDisplayName} onChange={(e) => setEditDisplayName(e.target.value)} maxLength={60} />
                <button
                  onClick={() => setPendingAction({ type: 'rename', target: selected, name: editDisplayName, title: 'تغییر نام نمایشی کاربر', desc: `نام ${selected.displayName} به «${editDisplayName}» تغییر می‌یابد.` })}
                  className="shahryar-btn-primary w-full text-xs"
                >
                  ثبت نام جدید
                </button>
              </div>
            ) : null}

            {canLeaderAction ? (
              <div className="p-4 rounded-2xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-3">
                <div className="text-sm font-bold flex items-center gap-2"><Gift className="w-4 h-4 text-[#C98A18]" /> اعطای سکه و امتیاز</div>
                <div className="grid grid-cols-2 gap-2">
                  <input type="number" className="shahryar-input" value={grantCoins} onChange={(e) => setGrantCoins(e.target.value)} placeholder="سکه" />
                  <input type="number" className="shahryar-input" value={grantScore} onChange={(e) => setGrantScore(e.target.value)} placeholder="امتیاز" />
                </div>
                <button
                  onClick={() => setPendingAction({ type: 'grant', target: selected, coins: grantCoins, score: grantScore, title: 'اعطای منابع به کاربر', desc: `${grantCoins} سکه و ${grantScore} امتیاز به ${selected.displayName} اضافه می‌شود.` })}
                  className="shahryar-btn-primary w-full text-xs"
                >
                  اعطای منابع
                </button>
              </div>
            ) : null}

            <div className="p-4 rounded-2xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-3">
              <div className="text-sm font-bold flex items-center gap-2"><Ban className="w-4 h-4 text-[#A33232]" /> جریمه و سکوت موقت</div>
              <div className="grid grid-cols-2 gap-2">
                <input type="number" min={0} className="shahryar-input" value={fineCoins} onChange={(e) => setFineCoins(e.target.value)} placeholder="جریمه سکه" />
                <input type="number" min={1} className="shahryar-input" value={muteHours} onChange={(e) => setMuteHours(e.target.value)} placeholder="ساعت سکوت" />
              </div>
              <div className="grid grid-cols-2 gap-2">
                <button
                  onClick={() => setPendingAction({ type: 'punish', target: selected, punishmentType: 'fine', fine: fineCoins, danger: true, title: 'صدور جریمه مالی', desc: `${fineCoins} سکه از ${selected.displayName} کسر می‌شود.` })}
                  className="shahryar-btn-secondary text-xs"
                >
                  جریمه سکه
                </button>
                <button
                  onClick={() => setPendingAction({ type: 'punish', target: selected, punishmentType: 'temp_mute', hours: muteHours, danger: true, title: 'سکوت موقت کاربر', desc: `${selected.displayName} به مدت ${muteHours} ساعت سکوت می‌شود.` })}
                  className="shahryar-btn-secondary text-xs"
                >
                  سکوت موقت
                </button>
              </div>
            </div>
          </div>

          {canLeaderAction ? (
            <div className="flex flex-wrap gap-2 pt-2 border-t border-[#D5C3AA]/60">
              {selected.role !== 'leader' ? (
                <button
                  onClick={() => setPendingAction({
                    type: 'toggle_mayor',
                    target: selected,
                    title: selected.role === 'mayor' ? 'عزل شهردار' : 'انتصاب به‌عنوان شهردار',
                    desc: `نقش ${selected.displayName} در روستا تغییر می‌کند و در جدول roleAssignments ثبت می‌شود.`,
                  })}
                  className="shahryar-btn-secondary flex items-center gap-1.5 text-xs"
                >
                  <Shield className="w-4 h-4 text-[#147A7E]" />
                  {selected.role === 'mayor' ? 'عزل از شهرداری' : 'انتصاب به‌عنوان شهردار'}
                </button>
              ) : null}

              {selected.accountStatus !== 'banned' ? (
                <button
                  onClick={() => setPendingAction({
                    type: 'punish',
                    target: selected,
                    punishmentType: 'permanent_ban',
                    danger: true,
                    title: 'مسدودسازی دائمی حساب',
                    desc: `دسترسی ${selected.displayName} به تمام فعالیت‌های روستا مسدود می‌شود.`,
                  })}
                  className="shahryar-btn-danger flex items-center gap-1.5 text-xs"
                >
                  <Ban className="w-4 h-4" />
                  بن دائمی
                </button>
              ) : null}

              {selected.accountStatus !== 'active' ? (
                <button
                  onClick={() => setPendingAction({
                    type: 'restore',
                    target: selected,
                    title: 'بازگردانی حساب کاربر',
                    desc: `حساب ${selected.displayName} مجدداً به وضعیت فعال بازمی‌گردد.`,
                  })}
                  className="shahryar-btn-primary flex items-center gap-1.5 text-xs"
                >
                  <RotateCcw className="w-4 h-4" />
                  بازگردانی حساب
                </button>
              ) : null}
            </div>
          ) : null}
        </div>
      ) : null}

      <ConfirmReasonModal
        open={Boolean(pendingAction)}
        title={pendingAction?.title || ''}
        description={pendingAction?.desc || ''}
        danger={Boolean(pendingAction?.danger)}
        onCancel={() => setPendingAction(null)}
        onConfirm={executePending}
      />
    </div>
  );
}
