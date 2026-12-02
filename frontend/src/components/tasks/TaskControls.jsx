function TaskControls({
  onPageSizeChange,
  onPriorityChange,
  onReset,
  onSearchChange,
  onSortByChange,
  onSortDirectionChange,
  onStatusChange,
  pageSize,
  priority,
  search,
  sortBy,
  sortDirection,
  status,
}) {
  return (
    <section className="task-controls" aria-label="Search, filter, and sort tasks">
      <div className="task-control-field task-control-search">
        <label htmlFor="task-search">Search tasks</label>
        <input
          autoComplete="off"
          id="task-search"
          maxLength={100}
          onChange={(event) => onSearchChange(event.target.value)}
          placeholder="Search title or description"
          type="search"
          value={search}
        />
      </div>

      <div className="task-control-field">
        <label htmlFor="task-status-filter">Status</label>
        <select
          id="task-status-filter"
          onChange={(event) => onStatusChange(event.target.value)}
          value={status}
        >
          <option value="">All statuses</option>
          <option value="TODO">To do</option>
          <option value="IN_PROGRESS">In progress</option>
          <option value="COMPLETED">Completed</option>
        </select>
      </div>

      <div className="task-control-field">
        <label htmlFor="task-priority-filter">Priority</label>
        <select
          id="task-priority-filter"
          onChange={(event) => onPriorityChange(event.target.value)}
          value={priority}
        >
          <option value="">All priorities</option>
          <option value="LOW">Low</option>
          <option value="MEDIUM">Medium</option>
          <option value="HIGH">High</option>
        </select>
      </div>

      <div className="task-control-field">
        <label htmlFor="task-sort-field">Sort by</label>
        <select
          id="task-sort-field"
          onChange={(event) => onSortByChange(event.target.value)}
          value={sortBy}
        >
          <option value="createdAt">Creation date</option>
          <option value="title">Title</option>
          <option value="dueDate">Due date</option>
        </select>
      </div>

      <div className="task-control-field">
        <label htmlFor="task-sort-direction">Sort direction</label>
        <select
          id="task-sort-direction"
          onChange={(event) => onSortDirectionChange(event.target.value)}
          value={sortDirection}
        >
          <option value="desc">Descending</option>
          <option value="asc">Ascending</option>
        </select>
      </div>

      <div className="task-control-field">
        <label htmlFor="task-page-size">Tasks per page</label>
        <select
          id="task-page-size"
          onChange={(event) => onPageSizeChange(Number(event.target.value))}
          value={pageSize}
        >
          <option value={10}>10</option>
          <option value={20}>20</option>
          <option value={50}>50</option>
        </select>
      </div>

      <button
        className="task-button task-button-secondary task-reset-button"
        onClick={onReset}
        type="button"
      >
        Reset search and filters
      </button>
    </section>
  )
}

export default TaskControls
