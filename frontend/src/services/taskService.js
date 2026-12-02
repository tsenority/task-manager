function taskRequestBody(task) {
  return {
    title: task.title,
    description: task.description === '' ? null : task.description ?? null,
    status: task.status,
    priority: task.priority,
    dueDate: task.dueDate === '' ? null : task.dueDate ?? null,
  }
}

export function getTasks(requestProtected, query, { signal } = {}) {
  const searchParams = new URLSearchParams()
  const optionalFilters = ['search', 'status', 'priority']

  optionalFilters.forEach((key) => {
    const value = query[key]?.trim()
    if (value) {
      searchParams.set(key, value)
    }
  })

  searchParams.set('sortBy', query.sortBy)
  searchParams.set('direction', query.direction)
  searchParams.set('page', String(query.page))
  searchParams.set('size', String(query.size))

  return requestProtected(`/api/tasks?${searchParams.toString()}`, {
    method: 'GET',
    signal,
  })
}

export function getTaskStatistics(requestProtected, { signal } = {}) {
  return requestProtected('/api/tasks/statistics', {
    method: 'GET',
    signal,
  })
}

export function createTask(requestProtected, task, { signal } = {}) {
  return requestProtected('/api/tasks', {
    method: 'POST',
    body: taskRequestBody(task),
    signal,
  })
}

export function updateTask(requestProtected, taskId, task, { signal } = {}) {
  return requestProtected(`/api/tasks/${encodeURIComponent(taskId)}`, {
    method: 'PUT',
    body: taskRequestBody(task),
    signal,
  })
}

export function deleteTask(requestProtected, taskId, { signal } = {}) {
  return requestProtected(`/api/tasks/${encodeURIComponent(taskId)}`, {
    method: 'DELETE',
    signal,
  })
}
