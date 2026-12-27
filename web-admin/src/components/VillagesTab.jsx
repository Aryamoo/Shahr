import React, { useEffect, useState } from 'react';
import { doc, collection, serverTimestamp, writeBatch } from 'firebase/firestore';
import { Building2, Plus, CloudSun, Save, Copy, MapPin } from 'lucide-react';
import { db } from '../firebase.js';
import {
  BIOMES,
  SEASONS,
  WEATHERS,
  labelFor,
  randomId,
  generateVillageCode,
  appendGovernanceBundle,
  formatFaNumber,
  mapFirestoreError,
} from '../utils/security.js';
import { Badge, ConfirmReasonModal, EmptyState } from './UiPrimitives.jsx';

export default function VillagesTab({ villages, activeVillage, onSelectVillage, user, actorRole, notify }) {
  const [newName, setNewName] = useState('');
  const [newBiome, setNewBiome] = useState('zagros');
  const [creating, setCreating] = useState(false);

  const [envForm, setEnvForm] = useState({
    name: '',
    biome: 'zagros',
    season: 'spring',
    weather: 'sunny',
    budget: 1500,
    publicPlotQuota: 6,
    taxRate: 5,
    rulesNote: '',
  });
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!activeVillage) return;
    setEnvForm({
      name: activeVillage.name || '',
      biome: activeVillage.biome || 'zagros',
      season: activeVillage.season || 'spring',
      weather: activeVillage.weather || 'sunny',
      budget: Number(activeVillage.budget || 0),
      publicPlotQuota: Number(activeVillage.publicPlotQuota || 6),
      taxRate: Number(activeVillage.taxRate || 5),
      rulesNote: activeVillage.rulesNote || '',
    });
  }, [activeVillage?.villageId, activeVillage?.stateVersion]);

  const handleCreateVillage = async (e) => {
    e.preventDefault();
    const clean = newName.trim();
    if (clean.length < 2) {
      notify('error', 'نام روستا باید حداقل ۲ حرف باشد.');
      return;
    }
    setCreating(true);
    try {
      const villageId = randomId('vil', 12);
      const code = generateVillageCode();
      const batch = writeBatch(db);
      const vRef = doc(db, 'villages', villageId);

      batch.set(vRef, {
        villageId,
        name: clean.slice(0, 80),
        code,
        leaderId: user.uid,
        mayorId: '',
        biome: newBiome,
        season: 'spring',
        weather: 'sunny',
        budget: 1500,
        publicPlotQuota: 6,
        publicPlotsAllocated: 0,
        taxRate: 5,
        rulesNote: 'کمک به همسایه و آبیاری مزرعه امتیاز اجتماعی دارد.',
        stateVersion: 1,
        memberCount: 0,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });

      for (let y = 0; y < 4; y += 1) {
        for (let x = 0; x < 4; x += 1) {
          const plotId = `plot_${x}_${y}`;
          batch.set(doc(collection(vRef, 'plots'), plotId), {
            villageId,
            gridX: x,
            gridY: y,
            ownerId: '',
            ownerName: '',
            status: 'empty_public',
            landLevel: 1,
            cropType: 'none',
            plantedAtMs: 0,
            readyAtMs: 0,
            watered: false,
            houseLevel: 0,
            priceCoins: 100 + (x + y) * 15,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });
        }
      }

      appendGovernanceBundle(batch, db, {
        villageId,
        actorId: user.uid,
        actorRole: 'leader',
        eventType: 'village.created.v1',
        entityType: 'village',
        entityId: villageId,
        action: 'create_village_web',
        actionParams: { name: clean, biome: newBiome, code },
        stateAfter: { biome: newBiome, season: 'spring', weather: 'sunny', budget: 1500 },
        auditAction: 'village_created',
        reason: 'ساخت روستای جدید از پنل مدیریت کل وب',
        details: `کد دعوت: ${code}`,
        growthReward: 15,
      });

      batch.set(doc(collection(vRef, 'notifications'), randomId('ntf', 14)), {
        villageId,
        recipientId: 'all',
        title: `خوش آمدید به ${clean}`,
        body: `روستا با کد دعوت ${code} از پنل مدیریت تأسیس شد.`,
        category: 'welcome',
        readFlag: false,
        createdAt: serverTimestamp(),
      });

      await batch.commit();
      setNewName('');
      onSelectVillage(villageId);
      notify('success', `روستای «${clean}» با کد ${code} و ۱۶ قطعه زمین ساخته شد.`);
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setCreating(false);
    }
  };

  const handleSaveEnv = async (reason) => {
    setConfirmOpen(false);
    if (!activeVillage) return;
    setSaving(true);
    try {
      const nextVersion = Number(activeVillage.stateVersion || 1) + 1;
      const vRef = doc(db, 'villages', activeVillage.villageId);
      const batch = writeBatch(db);

      const safeBudget = Math.max(0, Math.min(100000000, Math.round(Number(envForm.budget || 0))));
      const safeQuota = Math.max(0, Math.min(100, Math.round(Number(envForm.publicPlotQuota || 0))));
      const safeTax = Math.max(0, Math.min(50, Math.round(Number(envForm.taxRate || 0))));

      batch.update(vRef, {
        name: envForm.name.trim().slice(0, 80) || activeVillage.name,
        biome: envForm.biome,
        season: envForm.season,
        weather: envForm.weather,
        budget: safeBudget,
        publicPlotQuota: safeQuota,
        taxRate: safeTax,
        rulesNote: envForm.rulesNote.trim().slice(0, 500),
        stateVersion: nextVersion,
        updatedAt: serverTimestamp(),
      });

      appendGovernanceBundle(batch, db, {
        villageId: activeVillage.villageId,
        actorId: user.uid,
        actorRole: 'leader',
        eventType: 'environment.changed.v1',
        entityType: 'village',
        entityId: activeVillage.villageId,
        action: 'update_environment_web',
        actionParams: {
          biome: envForm.biome,
          season: envForm.season,
          weather: envForm.weather,
          taxRate: safeTax,
          budget: safeBudget,
        },
        stateBefore: {
          biome: activeVillage.biome,
          season: activeVillage.season,
          weather: activeVillage.weather,
          taxRate: activeVillage.taxRate,
          budget: activeVillage.budget,
        },
        stateAfter: {
          biome: envForm.biome,
          season: envForm.season,
          weather: envForm.weather,
          taxRate: safeTax,
          budget: safeBudget,
        },
        auditAction: 'environment_changed',
        reason,
        details: `فصل: ${labelFor(SEASONS, envForm.season)} | هوا: ${labelFor(WEATHERS, envForm.weather)} | مالیات: ${safeTax}%`,
        growthReward: 10,
      });

      batch.set(doc(collection(vRef, 'notifications'), randomId('ntf', 14)), {
        villageId: activeVillage.villageId,
        recipientId: 'all',
        title: 'به‌روزرسانی اقلیم و قوانین روستا',
        body: `فصل: ${labelFor(SEASONS, envForm.season)}، آب‌وهوا: ${labelFor(WEATHERS, envForm.weather)}، مالیات: ${safeTax}٪`,
        category: 'environment',
        readFlag: false,
        createdAt: serverTimestamp(),
      });

      await batch.commit();
      notify('success', 'تنظیمات محیط و اقتصاد روستا با موفقیت ذخیره و در AuditLog ثبت شد.');
    } catch (err) {
      notify('error', mapFirestoreError(err));
    } finally {
      setSaving(false);
    }
  };

  const canEditEnv = actorRole === 'global_admin' || actorRole === 'leader';

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
        <div className="lg:col-span-2 shahryar-card p-5 space-y-4">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-extrabold flex items-center gap-2">
              <Building2 className="w-5 h-5 text-[#147A7E]" />
              روستاهای فعال ({formatFaNumber(villages.length)})
            </h2>
          </div>

          {villages.length === 0 ? (
            <EmptyState
              icon={MapPin}
              title="هنوز روستایی ثبت نشده است"
              subtitle="از فرم کناری اولین روستای شهریار را بسازید تا زمین‌های ۴×۴ آماده شوند."
            />
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {villages.map((v) => {
                const selected = activeVillage?.villageId === v.villageId;
                return (
                  <button
                    key={v.villageId}
                    onClick={() => onSelectVillage(v.villageId)}
                    className={`text-right p-4 rounded-2xl border transition-all ${
                      selected
                        ? 'bg-[#D4EFEF]/60 border-[#147A7E] shadow-xs'
                        : 'bg-[#FAF4EA]/60 border-[#D5C3AA] hover:border-[#147A7E]/60'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-bold text-sm text-[#2B2118] truncate">{v.name}</span>
                      <Badge tone={selected ? 'primary' : 'neutral'}>{v.code}</Badge>
                    </div>
                    <div className="flex flex-wrap gap-1.5 mt-2.5 text-[11px] text-[#6D5D4E]">
                      <span>{labelFor(BIOMES, v.biome)}</span>
                      <span>•</span>
                      <span>{labelFor(SEASONS, v.season)}</span>
                      <span>•</span>
                      <span>{labelFor(WEATHERS, v.weather)}</span>
                    </div>
                    <div className="flex items-center justify-between mt-3 pt-2.5 border-t border-[#D5C3AA]/60 text-xs">
                      <span className="text-[#6D5D4E]">جمعیت: <strong className="text-[#2B2118]">{formatFaNumber(v.memberCount)}</strong></span>
                      <span className="text-[#593A03]">بودجه: <strong>{formatFaNumber(v.budget)}</strong></span>
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        <form onSubmit={handleCreateVillage} className="shahryar-card p-5 space-y-4 h-fit">
          <h2 className="text-base font-extrabold flex items-center gap-2">
            <Plus className="w-5 h-5 text-[#B85D3B]" />
            ساخت روستای جدید
          </h2>
          <label className="block space-y-1.5">
            <span className="text-xs font-semibold">نام روستا</span>
            <input
              className="shahryar-input"
              placeholder="مثال: باغ‌شهر نیاوران"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              maxLength={80}
              required
            />
          </label>
          <label className="block space-y-1.5">
            <span className="text-xs font-semibold">اقلیم (Biome)</span>
            <select className="shahryar-input" value={newBiome} onChange={(e) => setNewBiome(e.target.value)}>
              {BIOMES.map((b) => (
                <option key={b.key} value={b.key}>{b.label}</option>
              ))}
            </select>
          </label>
          <button type="submit" disabled={creating || !canEditEnv} className="shahryar-btn-primary w-full flex items-center justify-center gap-2">
            <Plus className="w-4 h-4" />
            {creating ? 'در حال ایجاد...' : 'ایجاد روستا با شبکه ۴×۴'}
          </button>
          <p className="text-[11px] text-[#6D5D4E] leading-5">
            هنگام ایجاد، ۱۶ قطعه زمین با کلید قطعی <code>plot_X_Y</code>، اعلان خوش‌آمد و لاگ ممیزی به‌صورت اتمیک ثبت می‌شود.
          </p>
        </form>
      </div>

      {activeVillage ? (
        <div className="shahryar-card p-5 space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-base font-extrabold flex items-center gap-2">
                <CloudSun className="w-5 h-5 text-[#C98A18]" />
                تنظیمات محیط، اقلیم و اقتصاد: {activeVillage.name}
              </h2>
              <p className="text-xs text-[#6D5D4E] mt-1">
                نسخه وضعیت: {formatFaNumber(activeVillage.stateVersion)} • زمین تخصیص‌یافته: {formatFaNumber(activeVillage.publicPlotsAllocated)} از {formatFaNumber(activeVillage.publicPlotQuota)}
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                navigator.clipboard?.writeText(activeVillage.code);
                notify('success', `کد دعوت ${activeVillage.code} کپی شد.`);
              }}
              className="shahryar-btn-secondary flex items-center gap-1.5 text-xs"
            >
              <Copy className="w-3.5 h-3.5" />
              کپی کد: {activeVillage.code}
            </button>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">نام روستا</span>
              <input className="shahryar-input" value={envForm.name} onChange={(e) => setEnvForm((f) => ({ ...f, name: e.target.value }))} />
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">اقلیم (Biome)</span>
              <select className="shahryar-input" value={envForm.biome} onChange={(e) => setEnvForm((f) => ({ ...f, biome: e.target.value }))}>
                {BIOMES.map((b) => <option key={b.key} value={b.key}>{b.label}</option>)}
              </select>
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">فصل</span>
              <select className="shahryar-input" value={envForm.season} onChange={(e) => setEnvForm((f) => ({ ...f, season: e.target.value }))}>
                {SEASONS.map((s) => <option key={s.key} value={s.key}>{s.label}</option>)}
              </select>
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">آب‌وهوا</span>
              <select className="shahryar-input" value={envForm.weather} onChange={(e) => setEnvForm((f) => ({ ...f, weather: e.target.value }))}>
                {WEATHERS.map((w) => <option key={w.key} value={w.key}>{w.label}</option>)}
              </select>
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">بودجه روستا (سکه)</span>
              <input type="number" min={0} max={100000000} className="shahryar-input" value={envForm.budget} onChange={(e) => setEnvForm((f) => ({ ...f, budget: e.target.value }))} />
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">نرخ مالیات (%)</span>
              <input type="number" min={0} max={50} className="shahryar-input" value={envForm.taxRate} onChange={(e) => setEnvForm((f) => ({ ...f, taxRate: e.target.value }))} />
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">سقف سهمیه زمین عمومی</span>
              <input type="number" min={0} max={100} className="shahryar-input" value={envForm.publicPlotQuota} onChange={(e) => setEnvForm((f) => ({ ...f, publicPlotQuota: e.target.value }))} />
            </label>
            <label className="block space-y-1.5">
              <span className="text-xs font-semibold">یادداشت قوانین روستا</span>
              <input className="shahryar-input" maxLength={500} value={envForm.rulesNote} onChange={(e) => setEnvForm((f) => ({ ...f, rulesNote: e.target.value }))} />
            </label>
          </div>

          <div className="flex justify-end">
            <button
              type="button"
              disabled={!canEditEnv || saving}
              onClick={() => setConfirmOpen(true)}
              className="shahryar-btn-primary flex items-center gap-2"
            >
              <Save className="w-4 h-4" />
              {saving ? 'در حال ذخیره...' : 'ذخیره تغییرات محیط و اقتصاد'}
            </button>
          </div>
        </div>
      ) : null}

      <ConfirmReasonModal
        open={confirmOpen}
        title="تأیید تغییر محیط و اقتصاد روستا"
        description={`تغییرات فصل، آب‌وهوا، مالیات و بودجه روی روستای «${activeVillage?.name || ''}» اعمال و به همه شهروندان اطلاع‌رسانی می‌شود.`}
        onCancel={() => setConfirmOpen(false)}
        onConfirm={handleSaveEnv}
      />
    </div>
  );
}
