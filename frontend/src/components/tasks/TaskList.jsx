import TaskCard from './TaskCard.jsx'

function TaskList({ isBusy, onDelete, onEdit, tasks }) {
  return (
    <ul className="task-list" aria-label="Your tasks">
      {tasks.map((task) => (
        <li key={task.id}>
          <TaskCard
            isBusy={isBusy}
            onDelete={onDelete}
            onEdit={onEdit}
            task={task}
          />
        </li>
      ))}
    </ul>
  )
}

export default TaskList
