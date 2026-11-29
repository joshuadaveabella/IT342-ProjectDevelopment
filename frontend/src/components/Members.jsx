import { useState } from 'react';
import api, { errorMessage, fieldErrors } from '../api';
import Avatar from './Avatar';
import { useAuth } from '../AuthContext';

export default function Members({ project, reload }) {
  const { user } = useAuth();
  const isLead = project.myRole === 'LEAD';
  const canEdit = isLead && !project.archived;
  const [email, setEmail] = useState('');
  const [emailError, setEmailError] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const act = async (fn) => {
    setError(''); setMessage('');
    try { await fn(); await reload(); } catch (e) { setError(errorMessage(e)); }
  };

  const invite = async (e) => {
    e.preventDefault();
    setError(''); setMessage(''); setEmailError('');
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) { setEmailError('Enter a valid email address'); return; }
    try {
      const r = await api.post(`/projects/${project.id}/invitations`, { email });
      setMessage(r.data.message);
      setEmail('');
      await reload();
    } catch (err) {
      setEmailError(fieldErrors(err).email || '');
      setError(errorMessage(err));
    }
  };

  return (
    <div className="two-col">
      <div className="card">
        <h2>Members</h2>
        {error && <p className="error" role="alert">{error}</p>}
        <table>
          <thead><tr><th>Name</th><th>Role</th>{canEdit && <th></th>}</tr></thead>
          <tbody>
            {project.members.map((m) => (
              <tr key={m.userId}>
                <td><span className="row"><Avatar name={m.fullName} url={m.avatarUrl} /> <span>{m.fullName}<br /><span className="muted small">{m.email}</span></span></span></td>
                <td>
                  {canEdit ? (
                    <select value={m.role} aria-label={`Role of ${m.fullName}`}
                      onChange={(e) => act(() => api.put(`/projects/${project.id}/members/${m.userId}`, { role: e.target.value }))}>
                      <option value="LEAD">LEAD</option><option value="MEMBER">MEMBER</option>
                    </select>
                  ) : <span className={`badge ${m.role}`}>{m.role}</span>}
                </td>
                {canEdit && (
                  <td>
                    <button className="btn ghost small-btn danger" disabled={m.email === user.email}
                      onClick={() => window.confirm(`Remove ${m.fullName}?`) && act(() => api.delete(`/projects/${project.id}/members/${m.userId}`))}>Remove</button>
                  </td>
                )}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {isLead && (
        <div>
          <form className="card form" onSubmit={invite} noValidate>
            <h2>Invite a member</h2>
            <p className="muted small">If the person already has an account they join now. Otherwise they join automatically when they register with this email.</p>
            {message && <p className="ok" role="status">{message}</p>}
            <label>Email
              <input type="email" value={email} disabled={project.archived} onChange={(e) => setEmail(e.target.value)} aria-invalid={!!emailError} />
              {emailError && <span className="field-error">{emailError}</span>}
            </label>
            <button className="btn" disabled={project.archived}>Invite</button>
          </form>
          {project.invitations.length > 0 && (
            <div className="card">
              <h3>Pending invitations</h3>
              <ul className="history">
                {project.invitations.map((i) => <li key={i.id}>{i.email}</li>)}
              </ul>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
