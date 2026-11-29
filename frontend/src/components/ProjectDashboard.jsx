import { useEffect, useState } from 'react';
import api, { errorMessage } from '../api';

export default function ProjectDashboard({ project }) {
  const [d, setD] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api.get(`/projects/${project.id}/dashboard`).then((r) => setD(r.data)).catch((e) => setError(errorMessage(e)));
  }, [project.id]);

  if (error) return <p className="error" role="alert">{error}</p>;
  if (!d) return <p className="muted">Loading…</p>;

  return (
    <div>
      <div className="stats">
        <div className="card stat"><b>{d.totalTasks}</b><span>Total tasks</span></div>
        <div className="card stat"><b>{d.byStatus.TO_DO}</b><span>To Do</span></div>
        <div className="card stat"><b>{d.byStatus.IN_PROGRESS}</b><span>In Progress</span></div>
        <div className="card stat"><b>{d.byStatus.DONE}</b><span>Done</span></div>
        <div className="card stat"><b>{d.completionRate}%</b><span>Completion</span></div>
      </div>
      <div className="progress" aria-hidden="true"><div style={{ width: `${d.completionRate}%` }} /></div>

      <div className="card">
        <div className="row between wrap"><h2>Overdue tasks</h2>
          {project.myRole === 'LEAD' && <a className="btn ghost" href={`/api/projects/${project.id}/dashboard.csv`}>Export CSV</a>}
        </div>
        {d.overdue.length === 0 ? <p className="muted">Nothing is overdue.</p> : (
          <table><thead><tr><th>Task</th><th>Owner</th><th>Days overdue</th></tr></thead>
            <tbody>{d.overdue.map((o) => <tr key={o.taskId}><td>{o.title}</td><td>{o.ownerName}</td><td>{o.daysOverdue}</td></tr>)}</tbody></table>
        )}
      </div>

      <div className="card">
        <h2>Workload per member</h2>
        <table><thead><tr><th>Member</th><th>Open tasks</th><th>Overdue</th></tr></thead>
          <tbody>{d.members.map((m) => <tr key={m.userId}><td>{m.fullName}</td><td>{m.openTasks}</td><td>{m.overdueTasks}</td></tr>)}</tbody></table>
      </div>
    </div>
  );
}
