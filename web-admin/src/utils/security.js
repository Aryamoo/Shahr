import { collection, doc, serverTimestamp } from 'firebase/firestore';

export const BIOMES = [
  { key: 'zagros', label: 'کوهپایه زاگرس' },
  { key: 'desert_oasis', label: 'واحه کویری' },
  { key: 'caspian_grove', label: 'باغ‌های کاسپین' },
  { key: 'khorasan_plain', label: 'دشت خراسان' },
];

export const SEASONS = [
  { key: 'spring', label: 'بهار' },
  { key: 'summer', label: 'تابستان' },
  { key: 'autumn', label: 'پاییز' },
  { key: 'winter', label: 'زمستان' },
];

export const WEATHERS = [
  { key: 'sunny', label: 'آفتابی' },
  { key: 'breezy', label: 'نسیم‌دار' },
  { key: 'rainy', label: 'بارانی' },
  { key: 'snowy', label: 'برفی' },
  { key: 'dusty', label: 'غبارآلود' },
];

export const ROLE_LABELS = {
  citizen: 'شهروند',
  mayor: 'شهردار',
  leader: 'رهبر',
  system: 'سیستم',
};

export const STATUS_LABELS = {
  active: 'فعال',
  muted: 'سکوت موقت',
  banned: 'مسدود دائم',
};

export const PUNISHMENT_LABELS = {
  fine: 'جریمه سکه',
  temp_mute: 'سکوت موقت',
  temp_restriction: 'محدودیت موقت',
  permanent_ban: 'بن دائمی',
};

export const REQUEST_LABELS = {
  public_plot: 'تخصیص زمین عمومی',
  aid: 'کمک‌هزینه',
  festival_idea: 'پیشنهاد جشنواره',
};

export const labelFor = (list, key) => list.find((item) => item.key === key)?.label || key;

export function randomId(prefix, len = 14) {
  const bytes = new Uint8Array(len);
  crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('');
  return `${prefix}_${hex.slice(0, len)}`;
}

export function generateVillageCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  const bytes = new Uint8Array(6);
  crypto.getRandomValues(bytes);
  return Array.from(bytes, (b) => chars[b % chars.length]).join('');
}

export async function sha256Hex(text) {
  const buf = new TextEncoder().encode(text);
  const hash = await crypto.subtle.digest('SHA-256', buf);
  return Array.from(new Uint8Array(hash), (b) => b.toString(16).padStart(2, '0')).join('');
}

export async function pickAuditableWinnerIndex(seedHash, ticketCount) {
  if (ticketCount <= 0) return -1;
  const digest = await sha256Hex(seedHash);
  const num = parseInt(digest.slice(0, 8), 16);
  return Math.abs(num) % ticketCount;
}

export function tsToMs(val) {
  if (!val) return 0;
  if (typeof val.toMillis === 'function') return val.toMillis();
  if (typeof val.seconds === 'number') return val.seconds * 1000;
  if (val instanceof Date) return val.getTime();
  return 0;
}

export function formatFaDate(val) {
  const ms = tsToMs(val);
  if (!ms) return '—';
  try {
    return new Intl.DateTimeFormat('fa-IR', {
      dateStyle: 'short',
      timeStyle: 'short',
    }).format(new Date(ms));
  } catch {
    return new Date(ms).toISOString();
  }
}

export function formatFaNumber(n) {
  const num = Number(n || 0);
  try {
    return new Intl.NumberFormat('fa-IR').format(num);
  } catch {
    return String(num);
  }
}

export function mapFirestoreError(err) {
  const code = err?.code || '';
  if (code === 'permission-denied') {
    return 'دسترسی رد شد. بررسی کنید با حساب مدیر تأییدشده وارد شده باشید و قوانین Firestore مستقر باشند.';
  }
  if (code === 'unavailable') {
    return 'ارتباط با سرور فایربیس موقتاً قطع است. اتصال اینترنت را بررسی کنید.';
  }
  if (code === 'auth/popup-closed-by-user') {
    return 'پنجره ورود گوگل بسته شد.';
  }
  if (code === 'auth/unauthorized-domain') {
    return 'این دامنه هنوز در Firebase Authentication (Authorized domains) مجاز نشده است.';
  }
  return err?.message || 'خطای غیرمنتظره در ارتباط با فایربیس رخ داد.';
}

/**
 * Append immutable AuditLog + EventLog + RewardLedger + DecisionTrace in an atomic batch.
 */
export function appendGovernanceBundle(
  batch,
  db,
  {
    villageId,
    actorId,
    actorRole,
    eventType,
    entityType,
    entityId,
    action,
    actionParams = {},
    stateBefore = {},
    stateAfter = {},
    context = {},
    auditAction,
    reason,
    details = '',
    semanticLabel = 'web_admin_governance',
    economicReward = 0,
    socialReward = 0,
    growthReward = 0,
    causationId = '',
    correlationId = randomId('corr', 12),
    rewards = {},
    cost = {},
    twoFactorConfirmed = true,
  }
) {
  const eventId = randomId('ev', 16);
  const totalReward = Number((economicReward + socialReward + growthReward).toFixed(4));
  const vRef = doc(db, 'villages', villageId);

  batch.set(doc(collection(vRef, 'eventLog'), eventId), {
    eventId,
    eventType,
    occurredAt: serverTimestamp(),
    actorId,
    actorRole,
    villageId,
    entityType,
    entityId,
    action,
    actionParams,
    stateBefore,
    stateAfter,
    context,
    outcome: 'success',
    outcomeReason: String(reason || 'ok').slice(0, 300),
    rewards,
    cost,
    sessionId: 'web_admin_console',
    deviceInfo: 'Web/AdminPanel',
    correlationId,
    causationId,
    schemaVersion: '1.0',
    source: 'admin_panel',
    semanticLabel,
    rewardSignal: totalReward,
  });

  const rewardId = `rw_${eventId.replace(/^ev_/, '')}`;
  batch.set(doc(collection(vRef, 'rewardLedger'), rewardId), {
    eventId,
    villageId,
    actorId,
    economicReward,
    socialReward,
    growthReward,
    totalReward,
    createdAt: serverTimestamp(),
  });

  const traceId = `tr_${eventId.replace(/^ev_/, '')}`;
  batch.set(doc(collection(vRef, 'decisionTraces'), traceId), {
    correlationId,
    causationId,
    eventId,
    villageId,
    actorId,
    eventType,
    createdAt: serverTimestamp(),
  });

  if (auditAction) {
    const auditId = randomId('aud', 16);
    batch.set(doc(collection(vRef, 'auditLogs'), auditId), {
      villageId,
      actorId,
      actorRole: actorRole === 'mayor' ? 'mayor' : 'leader',
      action: auditAction,
      targetId: entityId,
      reason: String(reason || 'عملیات مدیریتی وب').slice(0, 300),
      twoFactorConfirmed,
      details: String(details || '').slice(0, 600),
      createdAt: serverTimestamp(),
    });
  }

  return eventId;
}

export function replayVillageEvents(events, liveVillage) {
  const ordered = [...events].sort((a, b) => tsToMs(a.occurredAt) - tsToMs(b.occurredAt));
  const seenIds = new Set();
  let duplicates = 0;
  let compensatingCount = 0;
  let biome = liveVillage?.biome || 'zagros';
  let season = liveVillage?.season || 'spring';
  let weather = liveVillage?.weather || 'sunny';
  const userTotals = {};

  for (const ev of ordered) {
    if (seenIds.has(ev.eventId)) duplicates += 1;
    seenIds.add(ev.eventId);

    if (ev.eventType === 'correction.compensated.v1') compensatingCount += 1;
    if (ev.eventType === 'village.created.v1' || ev.eventType === 'environment.changed.v1') {
      if (ev.stateAfter?.biome) biome = ev.stateAfter.biome;
      if (ev.stateAfter?.season) season = ev.stateAfter.season;
      if (ev.stateAfter?.weather) weather = ev.stateAfter.weather;
    }

    const uid = ev.actorId || 'unknown';
    if (!userTotals[uid]) userTotals[uid] = { actions: 0, coinsDelta: 0, scoreDelta: 0 };
    userTotals[uid].actions += 1;
    userTotals[uid].coinsDelta += Number(ev.rewards?.coins || 0) - Number(ev.cost?.coins || 0);
    userTotals[uid].scoreDelta += Number(ev.rewards?.score || 0) - Number(ev.cost?.score || 0);
  }

  const envMatch =
    !liveVillage ||
    (liveVillage.biome === biome && liveVillage.season === season && liveVillage.weather === weather);

  return {
    eventsProcessed: ordered.length,
    duplicates,
    compensatingCount,
    reconstructedBiome: biome,
    reconstructedSeason: season,
    reconstructedWeather: weather,
    parityVerified: duplicates === 0 && envMatch,
    uniqueActors: Object.keys(userTotals).length,
  };
}

const PII_KEYS = new Set([
  'email',
  'fullName',
  'displayName',
  'ownerName',
  'targetName',
  'senderName',
  'requesterName',
  'winnerName',
  'ip',
  'deviceId',
]);

export async function exportAnonymizedDataset(events, { roleFilter = 'all', prefix = '', format = 'jsonl' }) {
  const salt = 'shahryar_ml_privacy_salt_v1';
  const filtered = events.filter((ev) => {
    const roleOk = roleFilter === 'all' || ev.actorRole === roleFilter;
    const prefixOk = !prefix.trim() || String(ev.eventType || '').startsWith(prefix.trim());
    return roleOk && prefixOk;
  });

  const tok = async (val) => {
    if (!val || val === 'system') return val || 'anon_none';
    const h = await sha256Hex(`${salt}::${val}`);
    return `anon_${h.slice(0, 16)}`;
  };

  const sanitizeMap = async (mapObj) => {
    const out = {};
    for (const [k, v] of Object.entries(mapObj || {})) {
      if (PII_KEYS.has(k)) continue;
      if (k.endsWith('UserId') || k === 'userId' || k === 'ownerId' || k === 'actorId') {
        out[k] = await tok(String(v));
      } else {
        out[k] = v;
      }
    }
    return out;
  };

  const rows = [];
  for (const ev of filtered) {
    const ms = tsToMs(ev.occurredAt);
    rows.push({
      event_id: ev.eventId || '',
      event_type: ev.eventType || '',
      occurred_at_utc: ms ? new Date(ms).toISOString() : '',
      actor_token: await tok(ev.actorId),
      actor_role: ev.actorRole || '',
      village_token: await tok(ev.villageId),
      entity_type: ev.entityType || '',
      action: ev.action || '',
      outcome: ev.outcome || '',
      semantic_label: ev.semanticLabel || '',
      reward_signal: Number(ev.rewardSignal || 0),
      source: ev.source || '',
      schema_version: ev.schemaVersion || '1.0',
      action_params: await sanitizeMap(ev.actionParams),
      state_before: await sanitizeMap(ev.stateBefore),
      state_after: await sanitizeMap(ev.stateAfter),
      context: await sanitizeMap(ev.context),
      rewards: await sanitizeMap(ev.rewards),
      cost: await sanitizeMap(ev.cost),
    });
  }

  if (format === 'csv') {
    const headers = [
      'event_id',
      'event_type',
      'occurred_at_utc',
      'actor_token',
      'actor_role',
      'village_token',
      'entity_type',
      'action',
      'outcome',
      'semantic_label',
      'reward_signal',
      'source',
      'schema_version',
    ];
    const esc = (v) => {
      const s = String(v ?? '');
      return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
    };
    const body = rows.map((r) => headers.map((h) => esc(r[h])).join(',')).join('\n');
    return { content: `\uFEFF${headers.join(',')}\n${body}`, count: rows.length, mime: 'text/csv;charset=utf-8' };
  }

  return {
    content: rows.map((r) => JSON.stringify(r)).join('\n'),
    count: rows.length,
    mime: 'application/x-ndjson;charset=utf-8',
  };
}

export function downloadTextFile(filename, content, mime) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
