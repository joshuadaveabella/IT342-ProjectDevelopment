import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import api, { errorMessage, fieldErrors } from '../api';

export default function Projects() {
  const navigate = useNavigate();
  const [projects, setProjects] = useState(null);
  const [error, setError] = useState('');
  const [form, setForm] = useState({ name: '', description: '' });
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.get('/projects').then((r) => setProjects(r.data)).catch((e) => setError(errorMessage(e)));
  }, []);

  const create = async (e) => {
    e.preventDefault();
    setError('');
    if (!form.name.trim()) { setErrors({ name: 'Project name is required' }); return; }
    setErrors({});
    setBusy(true);
    try {
      const r = await api.post('/projects', form);
      navigate(`/projects/${r.data.id}`);
    } catch (err) {
      setErrors(fieldErrors(err));
      setError(errorMessage(err));
    } finally { setBusy(false); }
  };

  return (
    <section>
      <h1>Projects</h1>
      <div className="two-col">
        <div>
          {error && <p className="error" role="alert">{error}</p>}
          {!projects && !error && <p className="muted">Loading…</p>}
          {projects && projects.length === 0 && (
            <div className="card"><p className="muted">You are not in any project yet. Create one, or ask a project lead to invite your email.</p></div>
          )}
          {projects && projects.map((p) => (
            <Link key={p.id} to={`/projects/${p.id}`} className="card project-card">
              <div className="row between">
                <strong>{p.name}</strong>
                <span>
                  {p.archived && <span className="badge ARCHIVED">ARCHIVED</span>}{' '}
                  <span className={`badge ${p.myRole}`}>{p.myRole}</span>
                </span>
              </div>
              {p.description && <p className="muted clamp">{p.description}</p>}
              <div className="muted small">{p.doneCount}/{p.taskCount} tasks done · {p.memberCount} member{p.memberCount === 1 ? '' : 's'}</div>
            </Link>
          ))}
        </div>
        <form className="card form" onSubmit={create} noValidate>
          <h2>New project</h2>
          <p className="muted small">You become the project lead and can invite members.</p>
          <label>Name
            <input value={form.name} maxLength={100} onChange={(e) => setForm({ ...form, name: e.target.value })} aria-invalid={!!errors.name} />
            {errors.name && <span className="field-error">{errors.name}</span>}
          </label>
          <label>Description (optional)
            <textarea rows={3} maxLength={1000} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            {errors.description && <span className="field-error">{errors.description}</span>}
          </label>
          <button className="btn" disabled={busy}>{busy ? 'Creating…' : 'Create project'}</button>
        </form>
      </div>
    </section>
  );
}
