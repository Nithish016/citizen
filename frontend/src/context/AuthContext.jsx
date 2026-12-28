import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { fetchCurrentUser, loginUser, registerUser } from '../services/authService';

const AuthContext = createContext(null);
const TOKEN_KEY = 'groundtruth_token';

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);

  const loadSession = useCallback(async () => {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) {
      setUser(null);
      setAuthLoading(false);
      return;
    }
    try {
      const res = await fetchCurrentUser();
      setUser(res?.data || res || null);
    } catch {
      localStorage.removeItem(TOKEN_KEY);
      setUser(null);
    } finally {
      setAuthLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSession();
    const onExpired = () => setUser(null);
    window.addEventListener('groundtruth:session-expired', onExpired);
    return () => window.removeEventListener('groundtruth:session-expired', onExpired);
  }, [loadSession]);

  const login = async (credentials) => {
    const res = await loginUser(credentials);
    const payload = res?.data || res;
    if (payload?.token) {
      localStorage.setItem(TOKEN_KEY, payload.token);
      setUser(payload.user || null);
    }
    return res;
  };

  const register = async (data) => {
    const res = await registerUser(data);
    const payload = res?.data || res;
    if (payload?.token) {
      localStorage.setItem(TOKEN_KEY, payload.token);
      setUser(payload.user || null);
    }
    return res;
  };

  const logout = () => {
    localStorage.removeItem(TOKEN_KEY);
    setUser(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        authLoading,
        login,
        register,
        logout,
        reloadSession: loadSession,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return ctx;
}
