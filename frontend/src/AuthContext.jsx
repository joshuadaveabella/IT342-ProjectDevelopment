import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { ensureCsrf } from './api';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

export const dashboardPath = (role) => (role === 'LEAD' ? '/lead' : '/member');

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();
  const signedIn = useRef(false);
  signedIn.current = !!user;

  // The server ended the session (8 h timeout, or password changed elsewhere): go to login with a message.
  useEffect(() => {
    const onExpired = () => {
      if (!signedIn.current) return;
      setUser(null);
      navigate('/login', { replace: true, state: { expired: true } });
    };
    window.addEventListener('session-expired', onExpired);
    return () => window.removeEventListener('session-expired', onExpired);
  }, [navigate]);

  // Restore the session (if any) on page load: the server is the source of truth.
  useEffect(() => {
    ensureCsrf()
      .then(() => api.get('/auth/me'))
      .then((r) => setUser(r.data))
      .catch(() => setUser(null))
      .finally(() => setLoading(false));
  }, []);

  const login = useCallback(async (email, password) => {
    await ensureCsrf();
    const r = await api.post('/auth/login', { email, password });
    setUser(r.data);
    return r.data;
  }, []);

  const loginWithGoogle = useCallback(async (credential) => {
    await ensureCsrf();
    const r = await api.post('/auth/google', { credential });
    setUser(r.data);
    return r.data;
  }, []);

  const register = useCallback(async (payload) => {
    await ensureCsrf();
    return (await api.post('/auth/register', payload)).data;
  }, []);

  const logout = useCallback(async () => {
    try { await api.post('/auth/logout'); } finally { setUser(null); }
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, login, loginWithGoogle, register, logout, updateUser: setUser }}>
      {children}
    </AuthContext.Provider>
  );
}
