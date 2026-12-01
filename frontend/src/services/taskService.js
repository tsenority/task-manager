function taskRequestBody(task) {
  return {
    title: task.title,
    description: task.description === '' ? null : task.description ?? null,
    status: task.status,
    priority: task.priority,
    dueDate: task.dueDate === '' ? null : task.dueDate ?? null,
  }
}

export function getTasks(requestProtected, { signal } = {}) {
  return requestProtected('/api/tasks?page=0&size=20', {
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
