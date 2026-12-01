const STATUS_LABELS = {
  TODO: 'To do',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
}

const PRIORITY_LABELS = {
  LOW: 'Low',
  MEDIUM: 'Medium',
  HIGH: 'High',
}

const STATUS_CLASSES = {
  TODO: 'task-status-todo',
  IN_PROGRESS: 'task-status-in-progress',
  COMPLETED: 'task-status-completed',
}

const PRIORITY_CLASSES = {
  LOW: 'task-priority-low',
  MEDIUM: 'task-priority-medium',
  HIGH: 'task-priority-high',
}

function TaskCard({ isBusy, onDelete, onEdit, task }) {
  const statusLabel = STATUS_LABELS[task.status] ?? task.status
  const priorityLabel = PRIORITY_LABELS[task.priority] ?? task.priority
  const statusClass = STATUS_CLASSES[task.status] ?? 'task-status-unknown'
  const priorityClass = PRIORITY_CLASSES[task.priority] ?? 'task-priority-unknown'

  return (
    <article className="task-card">
      <div className="task-card-heading">
        <h2>{task.title}</h2>
        <div className="task-badges" role="group" aria-label="Task status and priority">
          <span className={`task-badge ${statusClass}`}>{statusLabel}</span>
          <span className={`task-badge ${priorityClass}`}>{priorityLabel}</span>
        </div>
      </div>

      {task.description
        ? <p className="task-description">{task.description}</p>
        : <p className="task-description task-description-empty">No description</p>}

      <p className="task-due-date">
        <span>Due date: </span>
        {task.dueDate
          ? <time dateTime={task.dueDate}>{task.dueDate}</time>
          : 'Not set'}
      </p>

      <div className="task-card-actions">
        <button
          aria-label={`Edit ${task.title}`}
          className="task-button task-button-secondary"
          disabled={isBusy}
          onClick={() => onEdit(task)}
          type="button"
        >
          Edit
        </button>
        <button
          aria-label={`Delete ${task.title}`}
          className="task-button task-button-danger"
          disabled={isBusy}
          onClick={() => onDelete(task)}
          type="button"
        >
          Delete
        </button>
      </div>
    </article>
  )
}

export default TaskCard
