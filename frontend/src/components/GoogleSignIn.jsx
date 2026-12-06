import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import api, { errorMessage } from '../api';
import { dashboardPath, useAuth } from '../AuthContext';

const SCRIPT = 'https://accounts.google.com/gsi/client';

/**
 * "Sign in with Google" button. The backend verifies the Google token (React never sees a secret).
 * If Google's script cannot load (Google down or blocked) the button is replaced by a short note and
 * email/password sign-in keeps working.
 */
export default function GoogleSignIn({ onError }) {
  const { loginWithGoogle } = useAuth();
  const navigate = useNavigate();
  const holder = useRef(null);
  const [state, setState] = useState('loading'); // loading | ready | off | failed

  useEffect(() => {
    let cancelled = false;
    api.get('/auth/config')
      .then((r) => {
        if (cancelled) return;
        if (!r.data.googleEnabled) { setState('off'); return; }
        const start = () => {
          if (cancelled || !window.google?.accounts?.id) { setState('failed'); return; }
          window.google.accounts.id.initialize({
            client_id: r.data.googleClientId,
            callback: async (resp) => {
              try {
                const u = await loginWithGoogle(resp.credential);
                navigate(dashboardPath(u.role), { replace: true });
              } catch (err) { onError(errorMessage(err)); }
            },
          });
          window.google.accounts.id.renderButton(holder.current, { theme: 'outline', size: 'large', text: 'signin_with', width: 280 });
          setState('ready');
        };
        if (window.google?.accounts?.id) { start(); return; }
        const s = document.createElement('script');
        s.src = SCRIPT; s.async = true;
        s.onload = start;
        s.onerror = () => { if (!cancelled) setState('failed'); };
        document.head.appendChild(s);
      })
      .catch(() => { if (!cancelled) setState('off'); });
    return () => { cancelled = true; };
  }, [loginWithGoogle, navigate, onError]);

  if (state === 'off') return null;
  return (
    <div className="google-signin">
      <p className="muted small center">or</p>
      {state === 'loading' && <p className="muted small center">Loading Google sign-in…</p>}
      {state === 'failed' && <p className="muted small center">Google sign-in is unavailable right now. Please use your email and password.</p>}
      <div ref={holder} style={{ display: 'flex', justifyContent: 'center' }} />
    </div>
  );
}
