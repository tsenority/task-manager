function TaskPagination({ isLoading, onPageChange, page }) {
  if (!page || page.totalPages <= 1) {
    return null
  }

  return (
    <nav className="task-pagination" aria-label="Task list pages">
      <button
        className="task-button task-button-secondary"
        disabled={isLoading || page.first}
        onClick={() => onPageChange(page.page - 1)}
        type="button"
      >
        Previous
      </button>
      <p aria-live="polite" role="status">
        Page {page.page + 1} of {page.totalPages}
      </p>
      <button
        className="task-button task-button-secondary"
        disabled={isLoading || page.last}
        onClick={() => onPageChange(page.page + 1)}
        type="button"
      >
        Next
      </button>
    </nav>
  )
}

export default TaskPagination
