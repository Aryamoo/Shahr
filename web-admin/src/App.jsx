import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut } from 'firebase/auth';
import {
  collection,
  doc,
  getDoc,
  getDocs,
  limit,
  onSnapshot,
  orderBy,
  query,
  where,
} from 'firebase/firestore';
import {
  LayoutDashboard,
  Building2,
  Users,
  Trophy,
  Activity,
  ShieldCheck,
  LogOut,
  Coins,
  Scale,
  AlertCircle,
  RefreshCw,
  Crown,
  Menu,
  X,
} from 'lucide-react';
import {
  appCheckActive,
  auth,
  db,
  googleProvider,
  isFirebaseConfigured,
  ROOT_ADMIN_EMAIL,
} from './firebase.js';
import {
  BIOMES,
  SEASONS,
  WEATHERS,
  formatFaNumber,
  labelFor,
  mapFirestoreError,
} from './utils/security.js';
import {
  AccessDeniedView,
  Badge,
  ConfigMissingView,
  MetricCard,
  ToastBanner,
} from './components/UiPrimitives.jsx';
import VillagesTab from './components/VillagesTab.jsx';
import CitizensTab from './components/CitizensTab.jsx';
import GovernanceTab from './components/GovernanceTab.jsx';
import AuditMlTab from './components/AuditMlTab.jsx';
import AdminsTab from './components/AdminsTab.jsx';

const NAV_ITEMS = [
  { id: 'overview', label: 'داشبورد', icon: LayoutDashboard },
  { id: 'villages', label: 'روستاها', icon: Building2 },
  { id: 'citizens', label: 'شهروندان', icon: Users },
  { id: 'governance', label: 'حکمرانی', icon: Trophy },
  { id: 'audit', label: 'رویداد و ML', icon: Activity },
  { id: 'admins', label: 'مدیران و امنیت', icon: ShieldCheck },
];

const ROLE_BADGE_LABELS = {
  global_admin: 'مدیر کل',
  leader: 'رهبر روستا',
  mayor: 'شهردار',
};

function LoginView({ onSignIn, signingIn, error }) {
  return (
    <div className="min-h-screen flex items-center justify-center p-6 bg-[#FAF4EA]">
      <div className="shahryar-card max-w-md w-full p-8 space-y-6 text-center">
        <div className="w-16 h-16 rounded-3xl bg-[#147A7E] text-white flex items-center justify-center mx-auto shadow-md">
          <Crown className="w-8 h-8" />
        </div>
        <div className="space-y-2">
          <h1 className="text-2xl font-extrabold text-[#2B2118]">پنل مدیریت کل شهریار</h1>
          <p className="text-sm text-[#6D5D4E] leading-7">
            مرکز فرماندهی زنده روستاها، اقتصاد، حکمرانی، لاگ‌های ممیزی و دیتاست یادگیری ماشین — متصل به Firebase Firestore.
          </p>
        </div>

        <div className="bg-[#FAF4EA] border border-[#D5C3AA] rounded-2xl p-3.5 text-xs text-[#6D5D4E] leading-6 text-right space-y-1">
          <div className="flex items-center gap-2 font-bold text-[#2B2118]">
            <ShieldCheck className="w-4 h-4 text-[#147A7E]" />
            ورود امن با حساب گوگل
          </div>
          <div>
            تنها مدیر ریشه، ایمیل‌های تأییدشده در <code className="text-[11px]">systemConfig/admins</code>، رهبران و شهرداران روستاها مجاز به ورود هستند.
          </div>
        </div>

        {error ? (
          <div className="bg-[#F6D8D8] border border-[#A33232]/30 text-[#4D1111] rounded-xl p-3 text-xs text-right leading-5">
            {error}
          </div>
        ) : null}

        <button
          onClick={onSignIn}
          disabled={signingIn}
          className="shahryar-btn-primary w-full py-3 flex items-center justify-center gap-2 text-sm"
        >
          {signingIn ? (
            <>
              <RefreshCw className="w-4 h-4 animate-spin" />
              در حال اتصال به گوگل...
            </>
          ) : (
            <>
              <ShieldCheck className="w-4 h-4" />
              ورود با حساب Google
            </>
          )}
        </button>

        <div className="flex items-center justify-center gap-2 text-[11px] text-[#6D5D4E]">
          <Badge tone={appCheckActive ? 'olive' : 'gold'}>
            {appCheckActive ? 'App Check فعال' : 'App Check وب در انتظار کلید'}
          </Badge>
        </div>
      </div>
    </div>
  );
}

function mapDocs(snap, idField = 'id') {
  return snap.docs.map((d) => {
    const data = d.data() || {};
    return {
      id: d.id,
      [idField]: data[idField] || d.id,
      ...data,
    };
  });
}

export default function App() {
  const [user, setUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [signingIn, setSigningIn] = useState(false);
  const [loginError, setLoginError] = useState('');

  const [roleLoading, setRoleLoading] = useState(false);
  const [actorRole, setActorRole] = useState(null); // 'global_admin' | 'leader' | 'mayor' | null
  const [isRootAdmin, setIsRootAdmin] = useState(false);

  const [activeTab, setActiveTab] = useState('overview');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [toast, setToast] = useState(null);

  const [villages, setVillages] = useState([]);
  const [activeVillageId, setActiveVillageId] = useState('');
  const [citizens, setCitizens] = useState([]);

  const [events, setEvents] = useState([]);
  const [lotteries, setLotteries] = useState([]);
  const [proposals, setProposals] = useState([]);
  const [requests, setRequests] = useState([]);
  const [punishments, setPunishments] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [eventLog, setEventLog] = useState([]);
  const [snapshots, setSnapshots] = useState([]);
  const [mlExports, setMlExports] = useState([]);

  const notify = useCallback((type, message) => {
    setToast({ type, message });
  }, []);

  useEffect(() => {
    if (!toast) return undefined;
    const t = setTimeout(() => setToast(null), 5000);
    return () => clearTimeout(t);
  }, [toast]);

  // Listen to Firebase Auth state
  useEffect(() => {
    if (!isFirebaseConfigured || !auth) {
      setAuthLoading(false);
      return undefined;
    }
    return onAuthStateChanged(auth, (fbUser) => {
      setUser(fbUser);
      setAuthLoading(false);
      if (!fbUser) {
        setActorRole(null);
        setIsRootAdmin(false);
        setVillages([]);
        setCitizens([]);
        setActiveVillageId('');
      }
    });
  }, []);

  // Resolve authorization role from Firestore rules hierarchy
  useEffect(() => {
    if (!user || !db) return undefined;
    let cancelled = false;

    const resolveRole = async () => {
      setRoleLoading(true);
      try {
        const emailLower = String(user.email || '').toLowerCase();
        const emailVerified = Boolean(user.emailVerified);

        if (emailVerified && emailLower === ROOT_ADMIN_EMAIL) {
          if (!cancelled) {
            setIsRootAdmin(true);
            setActorRole('global_admin');
          }
          return;
        }

        try {
          const adminSnap = await getDoc(doc(db, 'systemConfig', 'admins'));
          if (adminSnap.exists()) {
            const data = adminSnap.data() || {};
            const emails = Array.isArray(data.adminEmails)
              ? data.adminEmails.map((e) => String(e).toLowerCase())
              : [];
            const uids = Array.isArray(data.adminUids) ? data.adminUids : [];
            if ((emailVerified && emails.includes(emailLower)) || uids.includes(user.uid)) {
              if (!cancelled) {
                setIsRootAdmin(false);
                setActorRole('global_admin');
              }
              return;
            }
          }
        } catch (err) {
          if (err?.code !== 'permission-denied') {
            console.warn('Admin config check warning:', err?.code || err?.message);
          }
        }

        // Check village-scoped leader / mayor roles
        const [leaderSnap, mayorSnap] = await Promise.all([
          getDocs(query(collection(db, 'villages'), where('leaderId', '==', user.uid), limit(5))),
          getDocs(query(collection(db, 'villages'), where('mayorId', '==', user.uid), limit(5))),
        ]);

        if (!cancelled) {
          if (!leaderSnap.empty) {
            setActorRole('leader');
          } else if (!mayorSnap.empty) {
            setActorRole('mayor');
          } else {
            setActorRole(null);
          }
        }
      } catch (err) {
        if (!cancelled) {
          notify('error', mapFirestoreError(err));
          setActorRole(null);
        }
      } finally {
        if (!cancelled) setRoleLoading(false);
      }
    };

    resolveRole();
    return () => {
      cancelled = true;
    };
  }, [user, notify]);

  // Subscribe to villages
  useEffect(() => {
    if (!db || !user || !actorRole) return undefined;
    const unsubs = [];
    const onErr = (err) => notify('error', mapFirestoreError(err));

    if (actorRole === 'global_admin') {
      const q = query(collection(db, 'villages'), orderBy('createdAt', 'desc'), limit(50));
      unsubs.push(
        onSnapshot(
          q,
          (snap) => {
            const list = mapDocs(snap, 'villageId');
            setVillages(list);
            setActiveVillageId((prev) =>
              prev && list.some((v) => v.villageId === prev) ? prev : list[0]?.villageId || ''
            );
          },
          onErr
        )
      );
    } else {
      const field = actorRole === 'leader' ? 'leaderId' : 'mayorId';
      const q = query(collection(db, 'villages'), where(field, '==', user.uid), limit(25));
      unsubs.push(
        onSnapshot(
          q,
          (snap) => {
            const list = mapDocs(snap, 'villageId');
            setVillages(list);
            setActiveVillageId((prev) =>
              prev && list.some((v) => v.villageId === prev) ? prev : list[0]?.villageId || ''
            );
          },
          onErr
        )
      );
    }

    return () => unsubs.forEach((u) => u());
  }, [user, actorRole, notify]);

  // Subscribe to citizens
  useEffect(() => {
    if (!db || !user || !actorRole) return undefined;
    if (actorRole !== 'global_admin' && !activeVillageId) {
      setCitizens([]);
      return undefined;
    }

    const q =
      actorRole === 'global_admin'
        ? query(collection(db, 'users'), limit(250))
        : query(collection(db, 'users'), where('villageId', '==', activeVillageId), limit(250));

    return onSnapshot(
      q,
      (snap) => setCitizens(mapDocs(snap, 'userId')),
      (err) => notify('error', mapFirestoreError(err))
    );
  }, [user, actorRole, activeVillageId, notify]);

  // Subscribe to active village subcollections
  useEffect(() => {
    if (!db || !user || !actorRole || !activeVillageId) {
      setEvents([]);
      setLotteries([]);
      setProposals([]);
      setRequests([]);
      setPunishments([]);
      setAuditLogs([]);
      setEventLog([]);
      setSnapshots([]);
      setMlExports([]);
      return undefined;
    }

    const vRef = doc(db, 'villages', activeVillageId);
    const onSubErr = (err) => {
      if (err?.code === 'permission-denied') return;
      notify('error', mapFirestoreError(err));
    };

    const specs = [
      ['events', 'createdAt', 40, setEvents],
      ['lotteries', 'createdAt', 40, setLotteries],
      ['proposals', 'createdAt', 40, setProposals],
      ['requests', 'createdAt', 50, setRequests],
      ['punishments', 'createdAt', 50, setPunishments],
      ['auditLogs', 'createdAt', 100, setAuditLogs],
      ['eventLog', 'occurredAt', 120, setEventLog],
      ['stateSnapshots', 'createdAt', 30, setSnapshots],
      ['mlDatasetExports', 'createdAt', 30, setMlExports],
    ];

    const unsubs = specs.map(([colName, orderField, maxCount, setter]) =>
      onSnapshot(
        query(collection(vRef, colName), orderBy(orderField, 'desc'), limit(maxCount)),
        (snap) => setter(mapDocs(snap, 'id')),
        onSubErr
      )
    );

    return () => unsubs.forEach((u) => u());
  }, [user, actorRole, activeVillageId, notify]);

  const activeVillage = useMemo(
    () => villages.find((v) => v.villageId === activeVillageId) || null,
    [villages, activeVillageId]
  );

  const stats = useMemo(() => {
    const totalBudget = villages.reduce((s, v) => s + Number(v.budget || 0), 0);
    const totalCoins = citizens.reduce((s, c) => s + Number(c.coins || 0), 0);
    const pendingRequests = requests.filter((r) => r.status === 'pending').length;
    const activePunishments = punishments.filter(
      (p) => p.status === 'active' || p.status === 'appealed'
    ).length;
    return { totalBudget, totalCoins, pendingRequests, activePunishments };
  }, [villages, citizens, requests, punishments]);

  const handleSignIn = async () => {
    setSigningIn(true);
    setLoginError('');
    try {
      await signInWithPopup(auth, googleProvider);
    } catch (err) {
      setLoginError(mapFirestoreError(err));
    } finally {
      setSigningIn(false);
    }
  };

  const handleSignOut = async () => {
    try {
      await signOut(auth);
    } catch (err) {
      notify('error', mapFirestoreError(err));
    }
  };

  if (!isFirebaseConfigured) return <ConfigMissingView />;

  if (authLoading || (user && roleLoading)) {
    return (
      <div className="min-h-screen flex flex-col items-center justify-center gap-3 bg-[#FAF4EA] text-[#2B2118]">
        <RefreshCw className="w-7 h-7 text-[#147A7E] animate-spin" />
        <p className="text-sm font-semibold">در حال بررسی نشست امن و نقش مدیریتی...</p>
      </div>
    );
  }

  if (!user) {
    return <LoginView onSignIn={handleSignIn} signingIn={signingIn} error={loginError} />;
  }

  if (!actorRole) {
    return <AccessDeniedView email={user.email} onSignOut={handleSignOut} />;
  }

  const visibleNav = NAV_ITEMS.filter(
    (item) => item.id !== 'admins' || actorRole === 'global_admin'
  );

  return (
    <div className="min-h-screen bg-[#FAF4EA] text-[#2B2118] flex flex-col lg:flex-row">
      {/* Sidebar (Desktop) */}
      <aside className="hidden lg:flex lg:w-64 lg:shrink-0 flex-col bg-[#F5ECDE] border-l border-[#D5C3AA] p-4 gap-5">
        <div className="flex items-center gap-3 px-2 pt-1">
          <div className="w-11 h-11 rounded-2xl bg-[#147A7E] text-white flex items-center justify-center shadow-sm">
            <Crown className="w-6 h-6" />
          </div>
          <div className="min-w-0">
            <div className="font-extrabold text-base truncate">شهریار</div>
            <div className="text-[11px] text-[#6D5D4E] truncate">پنل مدیریت کل</div>
          </div>
        </div>

        <nav className="flex-1 space-y-1.5">
          {visibleNav.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                onClick={() => setActiveTab(item.id)}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-semibold transition-all ${
                  active
                    ? 'bg-[#147A7E] text-white shadow-xs'
                    : 'text-[#2B2118] hover:bg-[#EDE0CC]'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-3 rounded-2xl bg-[#FAF4EA] border border-[#D5C3AA] space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <Badge tone={actorRole === 'global_admin' ? 'gold' : 'primary'}>
              {ROLE_BADGE_LABELS[actorRole] || actorRole}
            </Badge>
            <Badge tone={appCheckActive ? 'olive' : 'neutral'}>
              {appCheckActive ? 'App Check' : 'Monitor'}
            </Badge>
          </div>
          <div className="text-xs font-medium text-[#2B2118] truncate" dir="ltr">
            {user.email}
          </div>
          <button
            onClick={handleSignOut}
            className="shahryar-btn-secondary w-full text-xs py-2 flex items-center justify-center gap-1.5"
          >
            <LogOut className="w-3.5 h-3.5" />
            خروج از حساب
          </button>
        </div>
      </aside>

      {/* Mobile Header */}
      <header className="lg:hidden sticky top-0 z-30 bg-[#F5ECDE]/95 backdrop-blur-sm border-b border-[#D5C3AA] px-4 py-3 flex items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="w-9 h-9 rounded-xl bg-[#147A7E] text-white flex items-center justify-center">
            <Crown className="w-5 h-5" />
          </div>
          <div>
            <div className="font-extrabold text-sm leading-tight">مدیریت کل شهریار</div>
            <div className="text-[11px] text-[#6D5D4E]">{ROLE_BADGE_LABELS[actorRole]}</div>
          </div>
        </div>
        <button
          onClick={() => setMobileMenuOpen((v) => !v)}
          className="p-2 rounded-xl bg-[#FAF4EA] border border-[#D5C3AA]"
          aria-label="منو"
        >
          {mobileMenuOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
        </button>
      </header>

      {mobileMenuOpen ? (
        <div className="lg:hidden bg-[#F5ECDE] border-b border-[#D5C3AA] p-3 space-y-2">
          <div className="grid grid-cols-2 gap-2">
            {visibleNav.map((item) => {
              const Icon = item.icon;
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  onClick={() => {
                    setActiveTab(item.id);
                    setMobileMenuOpen(false);
                  }}
                  className={`flex items-center gap-2 px-3 py-2.5 rounded-xl text-xs font-semibold ${
                    active ? 'bg-[#147A7E] text-white' : 'bg-[#FAF4EA] text-[#2B2118]'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span>{item.label}</span>
                </button>
              );
            })}
          </div>
          <button
            onClick={handleSignOut}
            className="shahryar-btn-secondary w-full text-xs py-2 flex items-center justify-center gap-1.5"
          >
            <LogOut className="w-3.5 h-3.5" />
            خروج ({user.email})
          </button>
        </div>
      ) : null}

      {/* Main Content */}
      <main className="flex-1 p-4 md:p-6 lg:p-8 max-w-7xl w-full mx-auto space-y-6">
        {/* Top bar with active village selector */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-extrabold text-[#2B2118]">
              {NAV_ITEMS.find((n) => n.id === activeTab)?.label || 'داشبورد'}
            </h1>
            {activeVillage ? (
              <p className="text-xs text-[#6D5D4E] mt-1">
                روستای فعال: <strong className="text-[#2B2118]">{activeVillage.name}</strong> ({labelFor(BIOMES, activeVillage.biome)} • {labelFor(SEASONS, activeVillage.season)} • {labelFor(WEATHERS, activeVillage.weather)})
              </p>
            ) : (
              <p className="text-xs text-[#6D5D4E] mt-1">هیچ روستایی انتخاب نشده است.</p>
            )}
          </div>

          <div className="flex items-center gap-2.5 flex-wrap">
            {villages.length > 0 ? (
              <select
                className="shahryar-input py-2 text-xs min-w-[200px]"
                value={activeVillageId}
                onChange={(e) => setActiveVillageId(e.target.value)}
                aria-label="انتخاب روستای فعال"
              >
                {villages.map((v) => (
                  <option key={v.villageId} value={v.villageId}>
                    {v.name} ({v.code})
                  </option>
                ))}
              </select>
            ) : null}
            <Badge tone={appCheckActive ? 'olive' : 'gold'}>
              {appCheckActive ? 'App Check فعال' : 'App Check: حالت پایش'}
            </Badge>
          </div>
        </div>

        {activeTab === 'overview' ? (
          <div className="space-y-6">
            <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
              <MetricCard
                icon={Building2}
                label="روستاهای تحت مدیریت"
                value={formatFaNumber(villages.length)}
                tone="primary"
                sub={activeVillage ? `کد فعال: ${activeVillage.code}` : undefined}
              />
              <MetricCard
                icon={Users}
                label="شهروندان بارگذاری‌شده"
                value={formatFaNumber(citizens.length)}
                tone="olive"
                sub={actorRole === 'global_admin' ? 'در کل سرور' : 'در روستای فعال'}
              />
              <MetricCard
                icon={Coins}
                label="مجموع بودجه روستاها"
                value={formatFaNumber(stats.totalBudget)}
                tone="gold"
                sub={`نقدینگی شهروندان: ${formatFaNumber(stats.totalCoins)}`}
              />
              <MetricCard
                icon={AlertCircle}
                label="پرونده‌های نیازمند بررسی"
                value={formatFaNumber(stats.pendingRequests + stats.activePunishments)}
                tone={stats.pendingRequests + stats.activePunishments > 0 ? 'danger' : 'secondary'}
                sub={`درخواست: ${formatFaNumber(stats.pendingRequests)} • انضباطی: ${formatFaNumber(stats.activePunishments)}`}
              />
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
              <div className="shahryar-card p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <h2 className="font-extrabold text-sm flex items-center gap-2">
                    <Scale className="w-4 h-4 text-[#147A7E]" />
                    دسترسی سریع مدیریت
                  </h2>
                </div>
                <div className="grid grid-cols-2 gap-2.5">
                  <button onClick={() => setActiveTab('villages')} className="shahryar-btn-secondary text-xs py-3">ساخت یا تنظیم روستا</button>
                  <button onClick={() => setActiveTab('citizens')} className="shahryar-btn-secondary text-xs py-3">مدیریت شهروندان</button>
                  <button onClick={() => setActiveTab('governance')} className="shahryar-btn-secondary text-xs py-3">قرعه‌کشی و اعلان رسمی</button>
                  <button onClick={() => setActiveTab('audit')} className="shahryar-btn-secondary text-xs py-3">Replay و دیتاست ML</button>
                </div>
              </div>

              <div className="shahryar-card p-5 space-y-3">
                <h2 className="font-extrabold text-sm flex items-center gap-2">
                  <ShieldCheck className="w-4 h-4 text-[#3D6E47]" />
                  خلاصه وضعیت امنیت آنلاین
                </h2>
                <ul className="space-y-2 text-xs text-[#6D5D4E] leading-6">
                  <li>• قوانین سخت‌گیرانه Firestore مستقر و با ۱۲ تست شبیه‌ساز راستی‌آزمایی شده‌اند.</li>
                  <li>• تغییرات اقتصادی، جابه‌جایی روستا و خرید زمین به‌صورت اتمیک محافظت می‌شوند.</li>
                  <li>• اطلاعات شخصی (`userProfilesPrivate`) فقط برای خود کاربر قابل دسترسی است.</li>
                  <li>• تمام اقدامات مدیریتی همراه دلیل اجباری و تأیید دومرحله‌ای در `auditLogs` ثبت می‌شوند.</li>
                </ul>
              </div>
            </div>
          </div>
        ) : null}

        {activeTab === 'villages' ? (
          <VillagesTab
            villages={villages}
            activeVillage={activeVillage}
            onSelectVillage={setActiveVillageId}
            user={user}
            actorRole={actorRole}
            notify={notify}
          />
        ) : null}

        {activeTab === 'citizens' ? (
          <CitizensTab
            citizens={citizens}
            activeVillage={activeVillage}
            user={user}
            actorRole={actorRole}
            notify={notify}
          />
        ) : null}

        {activeTab === 'governance' ? (
          <GovernanceTab
            activeVillage={activeVillage}
            events={events}
            lotteries={lotteries}
            proposals={proposals}
            requests={requests}
            punishments={punishments}
            user={user}
            actorRole={actorRole}
            notify={notify}
          />
        ) : null}

        {activeTab === 'audit' ? (
          <AuditMlTab
            activeVillage={activeVillage}
            citizens={citizens}
            eventLog={eventLog}
            auditLogs={auditLogs}
            snapshots={snapshots}
            mlExports={mlExports}
            user={user}
            actorRole={actorRole}
            notify={notify}
          />
        ) : null}

        {activeTab === 'admins' && actorRole === 'global_admin' ? (
          <AdminsTab user={user} isRootAdmin={isRootAdmin} notify={notify} />
        ) : null}
      </main>

      <ToastBanner toast={toast} onClose={() => setToast(null)} />
    </div>
  );
}
