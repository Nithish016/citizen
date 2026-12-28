import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { fetchPlatformConfig, fetchSystemHealth } from '../services/api';
import { SUPPORTED_LANGUAGE_CODES, translations } from '../i18n/translations';

const PlatformContext = createContext(null);

export function PlatformProvider({ children }) {
  const [health, setHealth] = useState(null);
  const [config, setConfig] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [language, setLanguage] = useState(
    () => localStorage.getItem('groundtruth_lang') || 'en'
  );

  const changeLanguage = (lang) => {
    const normalized = String(lang || 'en').trim().toLowerCase();
    const next = SUPPORTED_LANGUAGE_CODES.includes(normalized) ? normalized : 'en';
    setLanguage(next);
    localStorage.setItem('groundtruth_lang', next);
  };

  const t = useCallback(
    (key) => {
      const lookup = (obj) => key.split('.').reduce((acc, part) => acc?.[part], obj);
      return lookup(translations[language]) ?? lookup(translations.en) ?? key;
    },
    [language]
  );

  const refreshStatus = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [healthData, configRes] = await Promise.all([
        fetchSystemHealth(),
        fetchPlatformConfig(),
      ]);
      setHealth(healthData || null);
      setConfig(configRes?.data || null);
    } catch (err) {
      setError(
        err?.response?.data?.message ||
          err?.message ||
          'Unable to reach GroundTruth AI Spring Boot API.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshStatus();
  }, [refreshStatus]);

  return (
    <PlatformContext.Provider
      value={{
        health,
        config,
        loading,
        error,
        refreshStatus,
        language,
        setLanguage: changeLanguage,
        t,
      }}
    >
      {children}
    </PlatformContext.Provider>
  );
}

export function usePlatform() {
  const ctx = useContext(PlatformContext);
  if (!ctx) {
    throw new Error('usePlatform must be used within a PlatformProvider');
  }
  return ctx;
}
