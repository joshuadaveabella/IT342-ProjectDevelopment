import { useState } from 'react';
import api, { errorMessage, fieldErrors } from '../api';
import Modal from './Modal';

/** Create (no task) or edit (task given) a task. Lead only; the server enforces this too. */
export default function TaskForm({ project, task, onClose, onSaved }) {
  const [form, setForm] = useState({
    title: task?.title || '',
    description: task?.description || '',
    dueDate: task?.dueDate || '',
    ownerId: task ? String(task.ownerId) : '',
    priority: task?.priority || '',
  });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    const v = {};
    if (!form.title.trim()) v.title = 'Title is required';
    if (!form.ownerId) v.ownerId = 'Choose an owner';
    setErrors(v);
    if (Object.keys(v).length) return;
    const body = {
      title: form.title,
      description: form.description,
      dueDate: form.dueDate || null,
      ownerId: Number(form.ownerId),
      priority: form.priority || null,
    };
    setBusy(true);
    try {
      if (task) await api.put(`/projects/${project.id}/tasks/${task.id}`, body);
      else await api.post(`/projects/${project.id}/tasks`, body);
      onSaved();
    } catch (err) {
      setErrors(fieldErrors(err));
      setError(errorMessage(err));
    } finally { setBusy(false); }
  };

  return (
    <Modal title={task ? 'Edit task' : 'New task'} onClose={onClose}>
      <form className="form" onSubmit={submit} noValidate>
        {error && <p className="error" role="alert">{error}</p>}
        <label>Title
          <input value={form.title} maxLength={150} onChange={set('title')} aria-invalid={!!errors.title} />
          {errors.title && <span className="field-error">{errors.title}</span>}
        </label>
        <label>Description (optional)
          <textarea rows={3} maxLength={2000} value={form.description} onChange={set('description')} />
        </label>
        <div className="two-col tight">
          <label>Owner
            <select value={form.ownerId} onChange={set('ownerId')} aria-invalid={!!errors.ownerId}>
              <option value="">Choose a member…</option>
              {project.members.map((m) => <option key={m.userId} value={m.userId}>{m.fullName}</option>)}
            </select>
            {errors.ownerId && <span className="field-error">{errors.ownerId}</span>}
          </label>
          <label>Due date (optional)
            <input type="date" value={form.dueDate} onChange={set('dueDate')} />
          </label>
        </div>
        <label>Priority (optional)
          <select value={form.priority} onChange={set('priority')}>
            <option value="">None</option>
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
          </select>
        </label>
        <div className="row">
          <button className="btn" disabled={busy}>{busy ? 'Saving…' : 'Save task'}</button>
          <button type="button" className="btn ghost" onClick={onClose}>Cancel</button>
        </div>
      </form>
    </Modal>
  );
}
