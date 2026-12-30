import { useEffect, useMemo, useState } from 'react';
import { Activity, AlertTriangle, CloudRain, Gauge, ShieldCheck, Users } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { fetchAdminHotspots, fetchOperationalImpactSnapshot } from '../../services/intelligenceService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

const CITY_COORDS = {
  'hyd-in': { name: 'Hyderabad', lat: 17.3850, lng: 78.4867 },
  'blr-in': { name: 'Bengaluru', lat: 12.9716, lng: 77.5946 },
  'che-in': { name: 'Chennai', lat: 13.0827, lng: 80.2707 },
  'mum-in': { name: 'Mumbai', lat: 19.0760, lng: 72.8777 },
  'del-in': { name: 'Delhi', lat: 28.6139, lng: 77.2090 },
  'pun-in': { name: 'Pune', lat: 18.5204, lng: 73.8567 },
};

function Metric({ label, value, detail, icon: Icon }) {
  return <div className="glass-card p-5 space-y-2">
    <div className="flex items-center justify-between text-slate-400 text-xs">
      <span>{label}</span><Icon className="w-4 h-4 text-cyan-300" />
    </div>
    <p className="font-display text-2xl font-bold text-white">{value}</p>
    <p className="text-xs text-slate-400">{detail}</p>
  </div>;
}

export default function AdminImpactCommandPage() {
  const { user } = useAuth();
  const cityId = localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';
  const [snapshot, setSnapshot] = useState(null);
  const [hotspots, setHotspots] = useState(null);
  const [weather, setWeather] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const load = async () => {
      setLoading(true);
      setError('');
      try {
        const [ops, spatial] = await Promise.all([
          fetchOperationalImpactSnapshot({ cityId }),
          fetchAdminHotspots({ cityId }),
        ]);
        if (!active) return;
        setSnapshot(ops?.data || null);
        setHotspots(spatial?.data || null);
      } catch (e) {
        if (active) setError(e?.response?.data?.message || 'Unable to load civic operations data.');
      } finally {
        if (active) setLoading(false);
      }
    };
    load();
    return () => { active = false; };
  }, [cityId]);

  useEffect(() => {
    let active = true;
    const point = CITY_COORDS[cityId] || CITY_COORDS['hyd-in'];
    const url = new URL('https://api.open-meteo.com/v1/forecast');
    url.search = new URLSearchParams({
      latitude: String(point.lat),
      longitude: String(point.lng),
      hourly: 'precipitation,precipitation_probability',
      forecast_days: '1',
      timezone: 'Asia/Kolkata',
    }).toString();
    fetch(url.toString())
      .then((r) => { if (!r.ok) throw new Error('Weather forecast unavailable'); return r.json(); })
      .then((data) => {
        if (!active) return;
        const rain = data?.hourly?.precipitation || [];
        const probability = data?.hourly?.precipitation_probability || [];
        const totalMm = rain.reduce((sum, value) => sum + (Number(value) || 0), 0);
        const maxProbability = Math.max(0, ...probability.map((v) => Number(v) || 0));
        const level = totalMm >= 25 || (totalMm >= 10 && maxProbability >= 70)
          ? 'HIGH' : totalMm >= 5 || maxProbability >= 50 ? 'MODERATE' : 'LOW';
        setWeather({ city: point.name, totalMm: Math.round(totalMm * 10) / 10, maxProbability, level });
      })
      .catch(() => { if (active) setWeather({ unavailable: true }); });
    return () => { active = false; };
  }, [cityId]);

  const drainageHotspots = useMemo(() => (hotspots?.heatmapCells || [])
    .filter((cell) => String(cell.dominantCategory || '').includes('DRAINAGE')), [hotspots]);
  const highRainExposure = weather?.level === 'HIGH' && drainageHotspots.length > 0;
  const sla = snapshot?.sla || {};
  const community = snapshot?.communityEvidence || {};

  return <div className="space-y-6">
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">Civic Impact Command Center</h1>
        <p className="text-sm text-slate-400 mt-1">Operational accountability, ward health, community evidence and rainfall context for {cityId}.</p>
      </div>
      <Link to="/admin/intelligence" className="px-3 py-2 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-200">AI Intelligence</Link>
    </div>

    {error && <ErrorState message={error} onRetry={() => window.location.reload()} />}
    {loading ? <LoadingSkeleton cards={4} /> : <>
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <Metric label="Active incidents" value={sla.activeIncidents ?? 0} detail="Not resolved or rejected" icon={Activity} />
        <Metric label="Overdue incidents" value={sla.overdueIncidents ?? 0} detail="Past pilot response target" icon={AlertTriangle} />
        <Metric label="Within target" value={`${sla.onTimeRatePercent ?? 100}%`} detail="Active cases still within target" icon={Gauge} />
        <Metric label="Community corroboration" value={`${community.corroborationRatePercent ?? 0}%`} detail={`${community.additionalCommunityReports ?? 0} additional linked reports`} icon={Users} />
      </div>

      <section className="glass-card p-5 space-y-3">
        <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2"><CloudRain className="w-5 h-5 text-sky-300" /> Rainfall-aware drainage watch</h2>
        {weather?.unavailable ? <p className="text-sm text-slate-400">Weather forecast is currently unavailable. Existing incident intelligence remains available.</p> : !weather ? <p className="text-sm text-slate-400">Loading forecast…</p> : <>
          <div className="flex flex-wrap gap-6 text-sm">
            <p className="text-slate-300">24-hour forecast rainfall: <strong className="text-white">{weather.totalMm} mm</strong></p>
            <p className="text-slate-300">Peak precipitation probability: <strong className="text-white">{weather.maxProbability}%</strong></p>
            <p className="text-slate-300">Rain level: <strong className={weather.level === 'HIGH' ? 'text-rose-300' : weather.level === 'MODERATE' ? 'text-amber-300' : 'text-emerald-300'}>{weather.level}</strong></p>
            <p className="text-slate-300">Drainage hotspot cells: <strong className="text-white">{drainageHotspots.length}</strong></p>
          </div>
          {highRainExposure && <p className="rounded-lg border border-rose-400/30 bg-rose-400/10 p-3 text-sm text-rose-200">Elevated watch: forecast rainfall is high and existing drainage reports are clustered. This is a screening signal, not a flood prediction.</p>}
        </>}
        <p className="text-xs text-slate-500">Forecast supplied by Open-Meteo. Rainfall totals and existing reports are contextual indicators only; they do not establish flood probability or causation.</p>
      </section>

      <section className="glass-card p-5 space-y-3">
        <h2 className="font-display text-lg font-semibold text-white">SLA escalation queue</h2>
        <p className="text-xs text-slate-400">{sla.policyNote}</p>
        {(sla.overdueQueue || []).length === 0 ? <p className="text-sm text-slate-400">No overdue incidents under the configured pilot targets.</p> :
          <div className="overflow-x-auto"><table className="w-full text-left text-xs">
            <thead className="text-slate-400"><tr><th className="py-2">Incident</th><th>Category</th><th>Priority</th><th>Ward</th><th>Overdue</th></tr></thead>
            <tbody>{sla.overdueQueue.map((item) => <tr key={item.incidentId} className="border-t border-slate-700/70 text-slate-200">
              <td className="py-3 font-mono">{item.incidentCode || item.incidentId}</td><td>{item.category}</td><td>{item.priority}</td><td>{item.wardId}</td><td className="text-rose-300">{item.hoursOverdue}h</td>
            </tr>)}</tbody>
          </table></div>}
      </section>

      <section className="glass-card p-5 space-y-3">
        <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2"><ShieldCheck className="w-5 h-5 text-teal-300" /> Ward civic health index</h2>
        <p className="text-xs text-slate-400">{snapshot?.methodology}</p>
        {(snapshot?.wardHealth || []).length === 0 ? <p className="text-sm text-slate-400">Ward health scores will appear when incidents have ward assignments.</p> :
          <div className="space-y-3">{snapshot.wardHealth.map((ward) => <div key={ward.wardId} className="grid grid-cols-[minmax(70px,1fr)_2fr_auto] items-center gap-3 text-xs">
            <span className="text-slate-200 truncate">{ward.wardId}</span>
            <div className="h-2 rounded-full bg-slate-700 overflow-hidden"><div className="h-full rounded-full bg-cyan-400" style={{ width: `${ward.healthScore}%` }} /></div>
            <span className="text-white tabular-nums">{ward.healthScore}/100</span>
            <span className="col-span-3 text-slate-500">{ward.incidentCount} incidents · {ward.activeCount} active · {ward.overdueCount} overdue · {ward.scoreLabel}</span>
          </div>)}</div>}
      </section>

      <section className="glass-card p-5 space-y-2">
        <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2"><Users className="w-5 h-5 text-violet-300" /> Community evidence and ground verification</h2>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3 text-xs">
          <div><p className="text-slate-400">Incidents with multiple reports</p><p className="text-xl text-white font-bold">{community.corroboratedIncidentCount ?? 0}</p></div>
          <div><p className="text-slate-400">Additional linked reports</p><p className="text-xl text-white font-bold">{community.additionalCommunityReports ?? 0}</p></div>
          <div><p className="text-slate-400">Verified incidents</p><p className="text-xl text-white font-bold">{community.verifiedIncidentCount ?? 0}</p></div>
          <div><p className="text-slate-400">Verification rate</p><p className="text-xl text-white font-bold">{community.verificationRatePercent ?? 0}%</p></div>
        </div>
        <p className="text-xs text-slate-500">{community.note} Citizens can still review repair status and submit verification from the incident details page.</p>
      </section>
    </>}
  </div>;
}
