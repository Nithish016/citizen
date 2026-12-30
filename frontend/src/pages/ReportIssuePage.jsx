import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Crosshair, Globe2, Mic, MicOff, Send } from 'lucide-react';
import { env } from '../config/env';
import { usePlatform } from '../context/PlatformContext';
import { useAuth } from '../context/AuthContext';
import { analyzeReport, submitReport } from '../services/reportService';
import { fetchCities } from '../services/publicService';
import IncidentMap from '../components/IncidentMap';
import ReportUpload from '../components/ReportUpload';
import AIAnalysisPanel from '../components/AIAnalysisPanel';

export default function ReportIssuePage() {
  const { config, t } = usePlatform();
  const { user } = useAuth();
  const [cities, setCities] = useState([]);
  const [activeCityId, setActiveCityId] = useState(
    () =>
      localStorage.getItem('groundtruth_city_id') ||
      user?.cityId ||
      config?.defaultCity?.cityId ||
      'hyd-in'
  );

  useEffect(() => {
    fetchCities()
      .then((list) => {
        if (Array.isArray(list)) setCities(list);
      })
      .catch(() => {});
    const syncCity = () => {
      setActiveCityId(
        localStorage.getItem('groundtruth_city_id') ||
          user?.cityId ||
          config?.defaultCity?.cityId ||
          'hyd-in'
      );
    };
    window.addEventListener('groundtruth:city-changed', syncCity);
    return () => window.removeEventListener('groundtruth:city-changed', syncCity);
  }, [user?.cityId, config?.defaultCity?.cityId]);

  const activeCity = cities.find((c) => c.cityId === activeCityId);
  const allCategoryDefs = config?.categories || [
    { code: 'POTHOLE_ROAD', label: 'Potholes & Damaged Roads' },
    { code: 'GARBAGE', label: 'Garbage Accumulation' },
    { code: 'WATER_LEAKAGE', label: 'Water Leakage' },
    { code: 'BLOCKED_DRAINAGE', label: 'Blocked Drainage' },
    { code: 'BROKEN_STREETLIGHT', label: 'Broken Streetlights' },
    { code: 'OTHER_INFRASTRUCTURE', label: 'Other Public Infrastructure' },
  ];
  const categories = activeCity?.enabledCategories?.length
    ? allCategoryDefs.filter((c) => activeCity.enabledCategories.includes(c.code))
    : allCategoryDefs;

  useEffect(() => {
    const coords = activeCity?.center?.coordinates;
    if (Array.isArray(coords) && coords.length === 2) {
      setLocation({ lat: Number(coords[1]), lng: Number(coords[0]) });
    }
  }, [activeCityId, activeCity]);

  const [category, setCategory] = useState('POTHOLE_ROAD');
  const [description, setDescription] = useState('');
  const [voiceLanguage, setVoiceLanguage] = useState('te-IN');
  const [voiceState, setVoiceState] = useState('');
  const [isListening, setIsListening] = useState(false);
  const recognitionRef = useRef(null);
  const [addressLabel, setAddressLabel] = useState('');
  const [file, setFile] = useState(null);
  const [location, setLocation] = useState({
    lat: env.defaultCity.lat,
    lng: env.defaultCity.lng,
  });
  const [gpsStatus, setGpsStatus] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [analyzing, setAnalyzing] = useState(false);
  const [aiAnalysis, setAiAnalysis] = useState(null);
  const [aiError, setAiError] = useState('');
  const [error, setError] = useState('');
  const [confirmation, setConfirmation] = useState(null);

  const wizardStep = confirmation ? 3 : file && description.trim().length >= 15 ? 2 : 1;

  useEffect(() => () => {
    recognitionRef.current?.stop?.();
  }, []);

  const toggleVoiceInput = () => {
    if (isListening) {
      recognitionRef.current?.stop?.();
      setIsListening(false);
      return;
    }
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRecognition) {
      setVoiceState('Voice input is not supported in this browser. Please type your description.');
      return;
    }
    const recognition = new SpeechRecognition();
    recognition.lang = voiceLanguage;
    recognition.continuous = true;
    recognition.interimResults = true;
    recognition.onstart = () => {
      setIsListening(true);
      setVoiceState('Listening… speak clearly about the civic issue.');
    };
    recognition.onresult = (event) => {
      const finalText = Array.from(event.results)
        .slice(event.resultIndex)
        .filter((result) => result.isFinal)
        .map((result) => result[0]?.transcript?.trim())
        .filter(Boolean)
        .join(' ');
      if (finalText) {
        setDescription((current) => `${current.trim()} ${finalText}`.trim());
        setVoiceState('Speech added to the description. Review it before submitting.');
      }
    };
    recognition.onerror = (event) => {
      setIsListening(false);
      setVoiceState(event.error === 'not-allowed'
        ? 'Microphone permission was denied. Allow microphone access or type your description.'
        : `Voice input stopped (${event.error}). You can try again or type instead.`);
    };
    recognition.onend = () => setIsListening(false);
    recognitionRef.current = recognition;
    try {
      recognition.start();
    } catch {
      setIsListening(false);
      setVoiceState('Could not start voice input. Please try again or type your description.');
    }
  };

  const detectGps = () => {
    setError('');
    if (!navigator.geolocation) {
      setGpsStatus('Browser geolocation is unavailable. Select a point on the map.');
      return;
    }
    setGpsStatus('Detecting current GPS coordinates...');
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLocation({
          lat: Number(pos.coords.latitude.toFixed(6)),
          lng: Number(pos.coords.longitude.toFixed(6)),
        });
        setGpsStatus('GPS location captured. You can fine-tune the marker on the map.');
      },
      () => {
        setGpsStatus('Location permission denied. Click on the map to place the pin.');
      },
      { enableHighAccuracy: true, timeout: 10000 }
    );
  };

  const triggerAiAnalysis = async (reportId) => {
    if (!reportId) return;
    setAnalyzing(true);
    setAiError('');
    try {
      const res = await analyzeReport(reportId);
      setAiAnalysis(res?.data || res || null);
    } catch (err) {
      setAiError(
        err?.response?.data?.message ||
          'AI analysis provider is currently unavailable. Your report has been saved safely.'
      );
    } finally {
      setAnalyzing(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setConfirmation(null);
    setAiAnalysis(null);
    setAiError('');

    if (description.trim().length < 15) {
      setError('Please describe the civic issue in at least 15 characters.');
      return;
    }
    if (!file) {
      setError('Please attach a photograph of the issue as evidence.');
      return;
    }

    const formData = new FormData();
    formData.append('category', category);
    formData.append('description', description.trim());
    formData.append('addressLabel', addressLabel.trim());
    formData.append('lat', String(location.lat));
    formData.append('lng', String(location.lng));
    formData.append('cityId', activeCityId);
    formData.append('photo', file);

    setSubmitting(true);
    try {
      const res = await submitReport(formData);
      const created = res?.data || res;
      setConfirmation(created);
      setDescription('');
      setAddressLabel('');
      setFile(null);
      if (created?.id) {
        await triggerAiAnalysis(created.id);
      }
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to submit report.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Report a Civic Issue
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Provide evidence photo, description, and GPS or manual map location. GPS permission is optional—click the map anytime to move the pin.
        </p>
      </div>

      <div className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/25 text-xs text-amber-200">
        <strong>Pilot Notice:</strong> Submitting a report to GroundTruth AI logs civic intelligence for pilot review and does not automatically register an official municipal complaint.
      </div>

      <div className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 text-xs flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-slate-300">
          <Globe2 className="w-4 h-4 text-cyan-400 shrink-0" />
          <span>
            Target City: <strong className="text-white">{activeCity?.name || activeCityId}</strong> ({activeCityId})
            {activeCity?.reportingInstructions ? ` — ${activeCity.reportingInstructions}` : ''}
          </span>
        </div>
        <Link to="/cities" className="text-cyan-300 hover:text-cyan-200 font-medium">
          Change City
        </Link>
      </div>

      {activeCity && !activeCity.active && (
        <div role="alert" className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-xs">
          <strong>City Inactive:</strong> Submissions are currently disabled for {activeCity.name}. Please switch to an active city on the Indian Cities page instead of submitting here.
        </div>
      )}

      <nav aria-label="Report submission wizard progress" className="grid grid-cols-3 gap-2 text-xs">
        {[
          [1, '1. Evidence & Details'],
          [2, '2. Map Location'],
          [3, '3. AI & Confirmation'],
        ].map(([stepNum, label]) => (
          <div
            key={stepNum}
            aria-current={wizardStep === stepNum ? 'step' : undefined}
            className={`px-3 py-2 rounded-xl border text-center font-medium ${
              wizardStep >= stepNum
                ? 'bg-cyan-500/15 border-cyan-400/35 text-cyan-200'
                : 'bg-navy-900 border-slate-800 text-slate-400'
            }`}
          >
            {label}
          </div>
        ))}
      </nav>

      {error && (
        <div role="alert" aria-live="assertive" className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-200 text-sm flex items-start gap-2.5">
          <AlertCircle className="w-5 h-5 text-rose-400 shrink-0 mt-0.5" />
          <span>{error}</span>
        </div>
      )}

      {confirmation && (
        <div className="p-4 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-100 text-sm flex items-start justify-between gap-3">
          <div className="flex items-start gap-2.5">
            <CheckCircle2 className="w-5 h-5 text-teal-400 shrink-0 mt-0.5" />
            <div>
              <p className="font-semibold">Report Submitted Successfully</p>
              <p className="text-xs text-teal-200/80 mt-0.5 font-mono">
                Reference ID: {confirmation.referenceCode || confirmation.id}
              </p>
            </div>
          </div>
          <Link
            to={confirmation.incidentId ? `/incidents/${confirmation.incidentId}` : '/citizen/reports'}
            className="text-xs font-semibold text-cyan-300 hover:text-cyan-200 shrink-0"
          >
            Track Incident &rarr;
          </Link>
        </div>
      )}

      <form onSubmit={handleSubmit} className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-6 space-y-5 glass-card p-6">
          <div className="space-y-1.5">
            <label className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Issue Category
            </label>
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value)}
              className="input-field"
            >
              {categories.map((cat) => (
                <option key={cat.code} value={cat.code}>
                  {t(`categories.${cat.code}`) !== `categories.${cat.code}`
                    ? t(`categories.${cat.code}`)
                    : cat.label}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Description
            </label>
            <div className="flex flex-wrap items-center gap-2">
              <label htmlFor="voice-language" className="text-xs text-slate-400">Voice language</label>
              <select
                id="voice-language"
                value={voiceLanguage}
                onChange={(e) => setVoiceLanguage(e.target.value)}
                disabled={isListening}
                className="input-field w-auto text-xs"
              >
                <option value="te-IN">Telugu</option>
                <option value="hi-IN">Hindi</option>
                <option value="en-IN">English (India)</option>
              </select>
              <button
                type="button"
                onClick={toggleVoiceInput}
                className={`inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border text-xs font-medium transition ${isListening ? 'bg-rose-500/15 border-rose-400/30 text-rose-200' : 'bg-cyan-500/15 border-cyan-400/30 text-cyan-200'}`}
                aria-pressed={isListening}
              >
                {isListening ? <MicOff className="w-3.5 h-3.5" /> : <Mic className="w-3.5 h-3.5" />}
                {isListening ? 'Stop listening' : 'Speak complaint'}
              </button>
            </div>
            <textarea
              rows={4}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Describe the hazard, landmark, and impact on commuters or residents..."
              className="input-field"
              required
            />
            {voiceState && <p className="text-xs text-cyan-300" role="status" aria-live="polite">{voiceState}</p>}
            <p className="text-[11px] text-slate-500">Voice recognition depends on browser support and microphone permission. Check the transcribed text before submitting.</p>
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-semibold uppercase tracking-wider text-slate-300">
              Landmark / Locality (Optional)
            </label>
            <input
              type="text"
              value={addressLabel}
              onChange={(e) => setAddressLabel(e.target.value)}
              placeholder="e.g., Madhapur Main Road near Metro Pillar 1732"
              className="input-field"
            />
          </div>

          <ReportUpload file={file} onFileChange={setFile} />

          <button
            type="submit"
            disabled={submitting}
            className="w-full inline-flex items-center justify-center gap-2 py-3 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold text-sm transition disabled:opacity-50"
          >
            <Send className="w-4 h-4" />
            {submitting ? 'Submitting Report...' : 'Submit Civic Report'}
          </button>
        </div>

        <div className="lg:col-span-6 space-y-5">
          <div className="glass-card p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="font-display text-base font-semibold text-white">
                  Pin Location on Map
                </h2>
                <p className="text-xs text-slate-400 font-mono mt-0.5">
                  {location.lat}, {location.lng}
                </p>
              </div>
              <button
                type="button"
                onClick={detectGps}
                className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl bg-teal-500/15 hover:bg-teal-500/25 border border-teal-400/30 text-teal-200 text-xs font-medium transition"
              >
                <Crosshair className="w-3.5 h-3.5" />
                Use GPS
              </button>
            </div>

            {gpsStatus && <p className="text-xs text-cyan-300">{gpsStatus}</p>}

            <IncidentMap
              pickerMode
              center={location}
              zoom={14}
              height="340px"
              selectedLocation={location}
              onSelectLocation={setLocation}
              showLegend={false}
            />
          </div>

          <AIAnalysisPanel
            analysis={aiAnalysis}
            analyzing={analyzing}
            aiError={aiError}
            onRetryAnalyze={
              confirmation?.id ? () => triggerAiAnalysis(confirmation.id) : undefined
            }
          />
        </div>
      </form>
    </div>
  );
}
