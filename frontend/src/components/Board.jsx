import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../api';
import Avatar from './Avatar';
import TaskForm from './TaskForm';
import TaskModal from './TaskModal';
import { useAuth } from '../AuthContext';

export const COLUMNS = [['TO_DO', 'To Do'], ['IN_PROGRESS', 'In Progress'], ['DONE', 'Done']];
const EMPTY = { owner: '', status: '', from: '', to: '', q: '' };

export default function Board({ project }) {
  const [tasks, setTasks] = useState(null);
  const [error, setError] = useState('');
  const [filters, setFilters] = useState(EMPTY);
  const [selected, setSelected] = useState(null);
  const [creating, setCreating] = useState(false);
  const { user } = useAuth();
  const [total, setTotal] = useState(0);
  const [dragOver, setDragOver] = useState(null);
  const [moving, setMoving] = useState(false);
  const isLead = project.myRole === 'LEAD';
  const PAGE_SIZE = 200;
  // Same rule as the server: the owner or a lead can change a status (the server still checks it)
  const canMove = (t) => !project.archived && (isLead || t.ownerId === user.id);

  const move = async (taskId, status) => {
    const t = tasks.find((x) => x.id === taskId);
    if (!t || t.status === status || moving) return;
    if (!canMove(t)) { setError('Only the task owner or a project lead can move this task.'); return; }
    setMoving(true);
    try {
      await api.patch(`/projects/${project.id}/tasks/${taskId}/status`, { status });
      await load();
    } catch (e) { setError(errorMessage(e)); await load(); }
    finally { setMoving(false); }
  };

  const load = useCallback(() => {
    const params = { size: PAGE_SIZE };
    Object.entries(filters).forEach(([k, v]) => { if (v !== '') params[k] = v; });
    return api.get(`/projects/${project.id}/tasks`, { params })
      .then((r) => { setTasks(r.data); setTotal(Number(r.headers['x-total-count'] || r.data.length)); setError(''); })
      .catch((e) => setError(errorMessage(e)));
  }, [project.id, filters]);

  useEffect(() => { load(); }, [load]);

  const set = (k) => (e) => setFilters({ ...filters, [k]: e.target.value });
  const filtered = Object.values(filters).some((v) => v !== '');
  const dropOn = (key) => (e) => {
    e.preventDefault(); setDragOver(null);
    const id = Number(e.dataTransfer.getData('text/plain'));
    if (id) move(id, key);
  };

  return (
    <div>
      <div className="card filters">
        <label>Keyword<input value={filters.q} onChange={set('q')} placeholder="Search titles" /></label>
        <label>Owner
          <select value={filters.owner} onChange={set('owner')}>
            <option value="">Everyone</option>
            {project.members.map((m) => <option key={m.userId} value={m.userId}>{m.fullName}</option>)}
          </select>
        </label>
        <label>Status
          <select value={filters.status} onChange={set('status')}>
            <option value="">Any</option>
            {COLUMNS.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
        <label>Due from<input type="date" value={filters.from} onChange={set('from')} /></label>
        <label>Due to<input type="date" value={filters.to} onChange={set('to')} /></label>
        <div className="row">
          {filtered && <button className="btn ghost" onClick={() => setFilters(EMPTY)}>Clear</button>}
          {isLead && <button className="btn" disabled={project.archived} onClick={() => setCreating(true)}>New task</button>}
        </div>
      </div>

      {error && <p className="error" role="alert">{error}</p>}
      {!tasks && !error && <p className="muted">Loading…</p>}

      {tasks && total > tasks.length && (
        <p className="notice">Showing the first {tasks.length} of {total} tasks. Use the filters to narrow the board.</p>
      )}
      {tasks && (
        <div className="board">
          {COLUMNS.map(([key, label]) => {
            const items = tasks.filter((t) => t.status === key);
            return (
              <div key={key} className={`column ${dragOver === key ? 'drop-target' : ''}`}
                onDragOver={(e) => { e.preventDefault(); setDragOver(key); }}
                onDragLeave={() => setDragOver((d) => (d === key ? null : d))}
                onDrop={dropOn(key)}>
                <h3>{label} <span className="count">{items.length}</span></h3>
                {items.length === 0 && <p className="muted small">No tasks</p>}
                {items.map((t) => (
                  <div key={t.id} role="button" tabIndex={0}
                    className={`task-card ${t.overdue ? 'is-overdue' : ''} ${canMove(t) ? 'movable' : ''}`}
                    draggable={canMove(t)}
                    onDragStart={(e) => e.dataTransfer.setData('text/plain', String(t.id))}
                    onClick={() => setSelected(t.id)}
                    onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); setSelected(t.id); } }}>
                    <strong>{t.title}</strong>
                    <span className="row small wrap">
                      <Avatar name={t.ownerName} url={t.ownerAvatarUrl} size={20} /> {t.ownerName}
                    </span>
                    <span className="row small wrap">
                      {t.dueDate && <span className="muted">Due {t.dueDate}</span>}
                      {t.overdue && <span className="badge OVERDUE">Overdue</span>}
                      {t.priority && <span className={`badge P-${t.priority}`}>{t.priority}</span>}
                    </span>
                  </div>
                ))}
              </div>
            );
          })}
        </div>
      )}

      {creating && (
        <TaskForm project={project} onClose={() => setCreating(false)} onSaved={() => { setCreating(false); load(); }} />
      )}
      {selected && (
        <TaskModal project={project} taskId={selected} onClose={() => setSelected(null)} onChanged={load} />
      )}
    </div>
  );
}
