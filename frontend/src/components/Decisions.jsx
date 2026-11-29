import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api';

export default function Decisions({ project }) {
  const [q, setQ] = useState('');
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => {
      api.get(`/projects/${project.id}/decisions`, { params: q.trim() ? { q } : {} })
        .then((r) => { setItems(r.data); setError(''); })
        .catch((e) => setError(errorMessage(e)));
    }, 250);
    return () => clearTimeout(timer);
  }, [project.id, q]);

  return (
    <div>
      <div className="card form">
        <label>Search decisions
          <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Keyword in the decision or task title" />
        </label>
      </div>
      {error && <p className="error" role="alert">{error}</p>}
      {items && items.length === 0 && <p className="muted">No decisions yet. Open a task, then use "Mark as decision" on a comment.</p>}
      {items && items.map((d) => (
        <div key={d.commentId} className="card">
          <div className="row between wrap small">
            <strong>{d.taskTitle}</strong>
            <span className="muted">{d.authorName} · {new Date(d.createdAt).toLocaleDateString()}</span>
          </div>
          <p className="pre">{d.body}</p>
        </div>
      ))}
    </div>
  );
}
