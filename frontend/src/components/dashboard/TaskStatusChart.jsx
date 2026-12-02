const CHART_SIZE = 120
const CHART_CENTER = CHART_SIZE / 2
const CHART_RADIUS = 43
const CHART_CIRCUMFERENCE = 2 * Math.PI * CHART_RADIUS

function TaskStatusChart({ statistics }) {
  const statuses = [
    { label: 'To do', count: statistics.pendingTasks, className: 'dashboard-status-todo' },
    {
      label: 'In progress',
      count: statistics.inProgressTasks,
      className: 'dashboard-status-in-progress',
    },
    {
      label: 'Completed',
      count: statistics.completedTasks,
      className: 'dashboard-status-completed',
    },
  ]

  if (statistics.totalTasks === 0) {
    return (
      <section className="dashboard-panel" aria-labelledby="task-status-chart-title">
        <h2 id="task-status-chart-title">Tasks by status</h2>
        <p className="dashboard-chart-empty" role="status">
          No task status data yet.
        </p>
      </section>
    )
  }

  let offset = 0
  const segments = statuses.map((status) => {
    const length = (status.count / statistics.totalTasks) * CHART_CIRCUMFERENCE
    const segment = { ...status, length, offset }
    offset += length
    return segment
  })

  return (
    <section className="dashboard-panel" aria-labelledby="task-status-chart-title">
      <h2 id="task-status-chart-title">Tasks by status</h2>
      <div className="dashboard-chart-layout">
        <div className="dashboard-donut">
          <svg
            aria-hidden="true"
            className="dashboard-donut-svg"
            viewBox={`0 0 ${CHART_SIZE} ${CHART_SIZE}`}
          >
            <circle
              className="dashboard-donut-track"
              cx={CHART_CENTER}
              cy={CHART_CENTER}
              r={CHART_RADIUS}
            />
            {segments.map((segment) => (
              <circle
                key={segment.label}
                className={`dashboard-donut-segment ${segment.className}`}
                cx={CHART_CENTER}
                cy={CHART_CENTER}
                r={CHART_RADIUS}
                stroke={segment.color}
                strokeDasharray={`${segment.length} ${CHART_CIRCUMFERENCE - segment.length}`}
                strokeDashoffset={-segment.offset}
              />
            ))}
          </svg>
          <div className="dashboard-donut-center" aria-hidden="true">
            <span>Total tasks</span>
            <strong>{statistics.totalTasks}</strong>
          </div>
        </div>
        <ul className="dashboard-chart-legend" aria-label="Task status counts">
          {statuses.map((status) => (
            <li key={status.label}>
              <span
                aria-hidden="true"
                className={`dashboard-legend-swatch ${status.className}`}
              />
              <span>{status.label}</span>
              <strong>{status.count}</strong>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}

export default TaskStatusChart
