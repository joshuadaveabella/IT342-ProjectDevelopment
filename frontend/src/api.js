import axios from 'axios';

// Same-origin requests (Vite proxy). Cookies (session + XSRF-TOKEN) are sent automatically;
// axios copies the XSRF-TOKEN cookie into the X-XSRF-TOKEN header on every write request.
const api = axios.create({
  baseURL: '/api',
  withCredentials: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  timeout: 15000, // never wait forever for the server
});

// A 401 from any normal API call means the session expired (or ended after a password change).
// AuthContext listens for this event, clears the user and redirects to the login page.
const AUTH_URLS = ['/auth/login', '/auth/google', '/auth/me', '/auth/csrf', '/auth/register',
  '/auth/forgot-password', '/auth/reset-password', '/auth/config'];
api.interceptors.response.use(
  (r) => r,
  (err) => {
    const url = err.config?.url || '';
    if (err.response?.status === 401 && !AUTH_URLS.some((u) => url.startsWith(u))) {
      window.dispatchEvent(new Event('session-expired'));
    }
    return Promise.reject(err);
  },
);

export const ensureCsrf = () => api.get('/auth/csrf');

export function errorMessage(err, fallback = 'Something went wrong. Please try again.') {
  if (err.code === 'ECONNABORTED') return 'The server took too long to answer. Please try again.';
  if (!err.response) return 'Cannot reach the server. Is the backend running?';
  if (err.response.status === 429) return err.response.data?.error || 'Too many attempts. Please wait and try again.';
  if (err.response.status >= 500 && !err.response.data?.error) return 'Something went wrong on the server. Please try again later.';
  return err.response.data?.error || fallback;
}
export const fieldErrors = (err) => err.response?.data?.fields || {};

export default api;
