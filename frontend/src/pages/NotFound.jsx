import { Link } from 'react-router-dom';
import { dashboardPath, useAuth } from '../AuthContext';

export default function NotFound() {
  const { user } = useAuth();
  return (
    <div className="auth-page">
      <div className="card">
        <h1>Page not found</h1>
        <p className="muted">The page you are looking for does not exist or was moved.</p>
        <p><Link className="btn" to={user ? dashboardPath(user.role) : '/login'}>{user ? 'Go to my dashboard' : 'Go to sign in'}</Link></p>
      </div>
    </div>
  );
}
