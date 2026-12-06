import { useCallback, useEffect, useState } from 'react';
import api, { errorMessage } from '../api';
import Avatar from './Avatar';
import Modal from './Modal';
import TaskForm from './TaskForm';

const LABEL = { TO_DO: 'To Do', IN_PROGRESS: 'In Progress', DONE: 'Done' };
const when = (iso) => (iso ? new Date(iso).toLocaleString() : '');

export default function TaskModal({ project, taskId, onClose, onChanged }) {
  const base = `/projects/${project.id}/tasks/${taskId}`;
  const isLead = project.myRole === 'LEAD';
  const [detail, setDetail] = useState(null);
  const [comments, setComments] = useState([]);
  const [error, setError] = useState('');
  const [body, setBody] = useState('');
  const [commentError, setCommentError] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [editText, setEditText] = useState('');
  const [editing, setEditing] = useState(false);
  const [posting, setPosting] = useState(false);

  const load = useCallback(async () => {
    try {
      const [d, c] = await Promise.all([api.get(base), api.get(`${base}/comments`)]);
      setDetail(d.data); setComments(c.data); setError('');
    } catch (e) { setError(errorMessage(e)); }
  }, [base]);

  useEffect(() => { load(); }, [load]);

  const run = async (fn) => {
    try { await fn(); setError(''); await load(); onChanged(); } catch (e) { setError(errorMessage(e)); }
  };

  const changeStatus = (e) => run(() => api.patch(`${base}/status`, { status: e.target.value }));

  const remove = async () => {
    if (!window.confirm('Delete this task and its discussion?')) return;
    try { await api.delete(base); onChanged(); onClose(); } catch (e) { setError(errorMessage(e)); }
  };

  const post = async (e) => {
    e.preventDefault();
    if (!body.trim()) { setCommentError('Comment cannot be empty'); return; }
    if (posting) return;
    setCommentError('');
    setPosting(true);
    try { await api.post(`${base}/comments`, { body }); setBody(''); await load(); }
    catch (err) { setCommentError(errorMessage(err)); }
    finally { setPosting(false); }
  };

  const saveEdit = (c) => run(async () => { await api.put(`${base}/comments/${c.id}`, { body: editText }); setEditingId(null); });
  const delComment = (c) => window.confirm('Delete this comment?') && run(() => api.delete(`${base}/comments/${c.id}`));
  const toggleDecision = (c) => run(() => api.put(`${base}/comments/${c.id}/decision`, { decision: !c.decision }));

  if (editing && detail) {
    return <TaskForm project={project} task={detail.task} onClose={() => setEditing(false)}
      onSaved={() => { setEditing(false); load(); onChanged(); }} />;
  }

  const t = detail?.task;
  return (
    <Modal title={t ? t.title : 'Task'} onClose={onClose} wide>
      {error && <p className="error" role="alert">{error}</p>}
      {!detail && !error && <p className="muted">Loading…</p>}
      {detail && (
        <>
          <div className="task-meta">
            <label>Status
              <select value={t.status} onChange={changeStatus} disabled={!detail.canChangeStatus}
                title={detail.canChangeStatus ? '' : 'Only the owner or a project lead can change the status'}>
                {Object.entries(LABEL).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
              </select>
            </label>
            <div><span className="muted small">Owner</span><br /><span className="row"><Avatar name={t.ownerName} url={t.ownerAvatarUrl} /> {t.ownerName}</span></div>
            <div><span className="muted small">Due</span><br />{t.dueDate || '—'} {t.overdue && <span className="badge OVERDUE">Overdue</span>}</div>
            <div><span className="muted small">Priority</span><br />{t.priority || '—'}</div>
          </div>
          {t.description && <p className="pre">{t.description}</p>}
          {isLead && !project.archived && (
            <div className="row">
              <button className="btn ghost" onClick={() => setEditing(true)}>Edit / reassign</button>
              <button className="btn ghost danger" onClick={remove}>Delete task</button>
            </div>
          )}

          <h3>Status history</h3>
          <ul className="history">
            {detail.history.map((h) => (
              <li key={h.id}>{h.oldStatus ? `${LABEL[h.oldStatus]} → ${LABEL[h.newStatus]}` : `Created as ${LABEL[h.newStatus]}`} <span className="muted small">by {h.changedBy}, {when(h.changedAt)}</span></li>
            ))}
          </ul>

          <h3>Discussion</h3>
          {comments.length === 0 && <p className="muted small">No comments yet.</p>}
          <ul className="comments">
            {comments.map((c) => (
              <li key={c.id} className={c.decision ? 'comment decision' : 'comment'}>
                <div className="row small wrap">
                  <Avatar name={c.authorName} url={c.authorAvatarUrl} size={22} />
                  <strong>{c.authorName}</strong>
                  <span className="muted">{when(c.createdAt)}{c.editedAt && ' · edited'}</span>
                  {c.decision && <span className="badge DECISION">Decision</span>}
                </div>
                {editingId === c.id ? (
                  <div className="form">
                    <textarea rows={2} maxLength={2000} value={editText} onChange={(e) => setEditText(e.target.value)} />
                    <div className="row"><button className="btn small-btn" onClick={() => saveEdit(c)}>Save</button>
                      <button className="btn ghost small-btn" onClick={() => setEditingId(null)}>Cancel</button></div>
                  </div>
                ) : <p className="pre">{c.body}</p>}
                <div className="row small">
                  {c.canEdit && editingId !== c.id && <button className="link-btn" onClick={() => { setEditingId(c.id); setEditText(c.body); }}>Edit</button>}
                  {c.canDelete && <button className="link-btn" onClick={() => delComment(c)}>Delete</button>}
                  {c.canMarkDecision && <button className="link-btn" onClick={() => toggleDecision(c)}>{c.decision ? 'Remove decision mark' : 'Mark as decision'}</button>}
                </div>
              </li>
            ))}
          </ul>

          {!project.archived && (
            <form className="form" onSubmit={post} noValidate>
              <label>Add a comment
                <textarea rows={3} maxLength={2000} value={body} onChange={(e) => setBody(e.target.value)} aria-invalid={!!commentError} />
                {commentError && <span className="field-error">{commentError}</span>}
              </label>
              <div><button className="btn" disabled={posting}>{posting ? 'Posting…' : 'Post comment'}</button></div>
            </form>
          )}
        </>
      )}
    </Modal>
  );
}
