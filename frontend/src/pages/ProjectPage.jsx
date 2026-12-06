import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import api, { errorMessage, fieldErrors } from '../api';
import Board from '../components/Board';
import Members from '../components/Members';
import Decisions from '../components/Decisions';
import ProjectDashboard from '../components/ProjectDashboard';

const TABS = [['board', 'Task board'], ['members', 'Members'], ['decisions', 'Decision log'], ['dashboard', 'Dashboard']];

export default function ProjectPage() {
  const { projectId } = useParams();
  const [project, setProject] = useState(null);
  const [error, setError] = useState('');
  const [tab, setTab] = useState('board');
  const [editing, setEditing] = useState(false);
  const [form, setForm] = useState({ name: '', description: '' });
  const [errors, setErrors] = useState({});
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    return api.get(`/projects/${projectId}`)
      .then((r) => { setProject(r.data); setError(''); })
      .catch((e) => setError(errorMessage(e)));
  }, [projectId]);

  useEffect(() => { setProject(null); setTab('board'); load(); }, [load]);

  if (error && !project) {
    return (<section><p className="error" role="alert">{error}</p><Link to="/projects">Back to projects</Link></section>);
  }
  if (!project) return <p className="muted">Loading…</p>;

  const isLead = project.myRole === 'LEAD';

  const startEdit = () => { setForm({ name: project.name, description: project.description || '' }); setErrors({}); setEditing(true); };

  const save = async (e) => {
    e.preventDefault();
    if (!form.name.trim()) { setErrors({ name: 'Project name is required' }); return; }
    if (busy) return;
    setBusy(true);
    try {
      await api.put(`/projects/${projectId}`, form);
      setEditing(false);
      await load();
    } catch (err) { setErrors({ ...fieldErrors(err), form: errorMessage(err) }); } finally { setBusy(false); }
  };

  const archive = async () => {
    if (!window.confirm('Archive this project? It becomes read-only until a lead reopens it.')) return;
    if (busy) return;
    setBusy(true);
    try { await api.post(`/projects/${projectId}/archive`); await load(); } catch (err) { setError(errorMessage(err)); } finally { setBusy(false); }
  };

  const restore = async () => {
    if (!window.confirm('Reopen this project? Members can change tasks and comments again.')) return;
    if (busy) return;
    setBusy(true);
    try { await api.post(`/projects/${projectId}/restore`); await load(); } catch (err) { setError(errorMessage(err)); } finally { setBusy(false); }
  };

  return (
    <section>
      <p className="small"><Link to="/projects">← All projects</Link></p>
      {editing ? (
        <form className="card form" onSubmit={save} noValidate>
          <h2>Edit project</h2>
          {errors.form && <p className="error" role="alert">{errors.form}</p>}
          <label>Name
            <input value={form.name} maxLength={100} onChange={(e) => setForm({ ...form, name: e.target.value })} aria-invalid={!!errors.name} />
            {errors.name && <span className="field-error">{errors.name}</span>}
          </label>
          <label>Description
            <textarea rows={3} maxLength={1000} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </label>
          <div className="row"><button className="btn" disabled={busy}>{busy ? 'Saving…' : 'Save'}</button><button type="button" className="btn ghost" onClick={() => setEditing(false)}>Cancel</button></div>
        </form>
      ) : (
        <div className="row between wrap">
          <div>
            <h1>{project.name} {project.archived && <span className="badge ARCHIVED">ARCHIVED</span>}</h1>
            {project.description && <p className="muted">{project.description}</p>}
          </div>
          <div className="row">
            <span className={`badge ${project.myRole}`}>You: {project.myRole}</span>
            {isLead && !project.archived && <button className="btn ghost" onClick={startEdit}>Edit</button>}
            {isLead && !project.archived && <button className="btn ghost" disabled={busy} onClick={archive}>Archive</button>}
            {isLead && project.archived && <button className="btn ghost" disabled={busy} onClick={restore}>Reopen project</button>}
          </div>
        </div>
      )}
      {project.archived && <p className="notice">This project is archived and read-only.</p>}
      {error && <p className="error" role="alert">{error}</p>}

      <div className="tabs" role="tablist">
        {TABS.map(([key, label]) => (
          <button key={key} role="tab" aria-selected={tab === key} className={tab === key ? 'tab active' : 'tab'} onClick={() => setTab(key)}>{label}</button>
        ))}
      </div>

      {tab === 'board' && <Board project={project} />}
      {tab === 'members' && <Members project={project} reload={load} />}
      {tab === 'decisions' && <Decisions project={project} />}
      {tab === 'dashboard' && <ProjectDashboard project={project} />}
    </section>
  );
}
