import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError } from '../api/apiClient.js'
import TaskForm from '../components/tasks/TaskForm.jsx'
import TaskList from '../components/tasks/TaskList.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { getTaskErrorMessage } from '../services/taskErrors.js'
import {
  createTask,
  deleteTask,
  getTasks,
  updateTask,
} from '../services/taskService.js'
import '../components/tasks/TasksPage.css'

function TasksPage() {
  const { requestProtected, user } = useAuth()
  const [taskPage, setTaskPage] = useState(null)
  const [isLoading, setIsLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [formState, setFormState] = useState(null)
  const [isMutating, setIsMutating] = useState(false)
  const [mutationNotice, setMutationNotice] = useState('')
  const [mutationRefreshPending, setMutationRefreshPending] = useState(false)
  const [deleteError, setDeleteError] = useState('')
  const currentUserRef = useRef(user)
  const isMountedRef = useRef(false)
  const loadRequestIdRef = useRef(0)
  const loadControllerRef = useRef(null)
  const mutationOwnersRef = useRef(new Set())
  currentUserRef.current = user

  const refreshTasks = useCallback(async (owner) => {
    if (!isMountedRef.current || !owner || currentUserRef.current !== owner) {
      return false
    }

    loadControllerRef.current?.abort()
    const controller = new AbortController()
    const requestId = ++loadRequestIdRef.current
    loadControllerRef.current = controller
    setIsLoading(true)
    setLoadError('')

    try {
      const response = await getTasks(requestProtected, { signal: controller.signal })
      if (
        !isMountedRef.current
        || controller.signal.aborted
        || requestId !== loadRequestIdRef.current
        || currentUserRef.current !== owner
      ) {
        return false
      }
      if (
        !response
        || !Array.isArray(response.content)
        || !Number.isFinite(response.totalElements)
        || response.totalElements < response.content.length
      ) {
        throw new ApiError('The server returned an invalid task page.', { kind: 'response' })
      }

      setTaskPage({ owner, response })
      return true
    } catch (error) {
      if (
        !isMountedRef.current
        || controller.signal.aborted
        || requestId !== loadRequestIdRef.current
        || currentUserRef.current !== owner
      ) {
        return false
      }
      if (error?.status === 401 || error?.kind === 'protected-unauthorized') {
        return false
      }
      setLoadError(getTaskErrorMessage(error))
      return false
    } finally {
      if (
        isMountedRef.current
        && requestId === loadRequestIdRef.current
        && currentUserRef.current === owner
      ) {
        loadControllerRef.current = null
        setIsLoading(false)
      }
    }
  }, [requestProtected])

  useEffect(() => {
    isMountedRef.current = true
    return () => {
      isMountedRef.current = false
    }
  }, [])

  useEffect(() => {
    setTaskPage(null)
    setFormState(null)
    setLoadError('')
    setDeleteError('')
    setMutationNotice('')
    setMutationRefreshPending(false)
    setIsMutating(false)

    if (!user) {
      setIsLoading(false)
      return undefined
    }

    void refreshTasks(user)
    return () => {
      loadRequestIdRef.current += 1
      loadControllerRef.current?.abort()
      loadControllerRef.current = null
    }
  }, [user, refreshTasks])

  const visiblePage = taskPage?.owner === user ? taskPage.response : null
  const visibleForm = formState?.owner === user ? formState : null
  const tasks = visiblePage?.content ?? []

  async function handleSaveTask(values, owner) {
    if (
      !isMountedRef.current
      || !owner
      || user !== owner
      || currentUserRef.current !== owner
    ) {
      return
    }

    if (mutationOwnersRef.current.has(owner.id)) {
      throw new ApiError('Another task change is already in progress.', { kind: 'busy' })
    }
    mutationOwnersRef.current.add(owner.id)
    setIsMutating(true)
    setMutationNotice('')
    setMutationRefreshPending(false)
    setDeleteError('')

    const editingTask = formState?.owner === owner ? formState.task : null
    try {
      if (editingTask) {
        await updateTask(requestProtected, editingTask.id, values)
      } else {
        await createTask(requestProtected, values)
      }
      if (!isMountedRef.current || currentUserRef.current !== owner) {
        return
      }

      setTaskPage(null)
      const action = editingTask ? 'updated' : 'created'
      setMutationNotice(`Task ${action} successfully. Refreshing the list…`)
      const refreshed = await refreshTasks(owner)
      if (!isMountedRef.current || currentUserRef.current !== owner) {
        return
      }

      setFormState(null)
      setMutationRefreshPending(!refreshed)
      setMutationNotice(
        refreshed
          ? `Task ${action} successfully.`
          : `Task ${action} successfully, but the list could not be refreshed. Retry loading the list to see the latest tasks.`,
      )
    } finally {
      mutationOwnersRef.current.delete(owner.id)
      if (isMountedRef.current && currentUserRef.current === owner) {
        setIsMutating(false)
      }
    }
  }

  async function handleDeleteTask(task) {
    const owner = user
    if (
      !owner
      || !isMountedRef.current
      || currentUserRef.current !== owner
      || mutationOwnersRef.current.has(owner.id)
    ) {
      return
    }
    if (!window.confirm(`Delete "${task.title}"? This action cannot be undone.`)) {
      return
    }

    mutationOwnersRef.current.add(owner.id)
    setIsMutating(true)
    setDeleteError('')
    setMutationNotice('')
    setMutationRefreshPending(false)
    try {
      await deleteTask(requestProtected, task.id)
      if (!isMountedRef.current || currentUserRef.current !== owner) {
        return
      }

      if (formState?.owner === owner && formState.task?.id === task.id) {
        setFormState(null)
      }
      setTaskPage(null)
      setMutationNotice('Task deleted successfully. Refreshing the list…')
      const refreshed = await refreshTasks(owner)
      if (!isMountedRef.current || currentUserRef.current !== owner) {
        return
      }
      setMutationRefreshPending(!refreshed)
      setMutationNotice(
        refreshed
          ? 'Task deleted successfully.'
          : 'Task deleted successfully, but the list could not be refreshed. Retry loading the list to see the latest tasks.',
      )
    } catch (error) {
      if (
        isMountedRef.current
        && currentUserRef.current === owner
        && error?.status !== 401
        && error?.kind !== 'protected-unauthorized'
      ) {
        setDeleteError(getTaskErrorMessage(error))
      }
    } finally {
      mutationOwnersRef.current.delete(owner.id)
      if (isMountedRef.current && currentUserRef.current === owner) {
        setIsMutating(false)
      }
    }
  }

  async function handleRetryTasks() {
    const owner = user
    const refreshed = await refreshTasks(owner)
    if (
      refreshed
      && isMountedRef.current
      && currentUserRef.current === owner
      && mutationRefreshPending
    ) {
      setMutationRefreshPending(false)
      setMutationNotice('Task list refreshed successfully.')
    }
  }

  function openCreateForm() {
    if (!user || currentUserRef.current !== user) {
      return
    }
    setMutationNotice('')
    setMutationRefreshPending(false)
    setDeleteError('')
    setFormState({ owner: user, task: null })
  }

  function openEditForm(task) {
    if (!user || currentUserRef.current !== user) {
      return
    }
    setMutationNotice('')
    setMutationRefreshPending(false)
    setDeleteError('')
    setFormState({ owner: user, task })
  }

  return (
    <section className="tasks-page" aria-labelledby="tasks-page-title">
      <header className="tasks-page-header">
        <div>
          <p className="tasks-page-eyebrow">Task Manager</p>
          <h1 id="tasks-page-title">Tasks</h1>
          <p className="tasks-page-description">
            Manage your tasks and keep track of what needs to get done.
          </p>
        </div>
        <button
          className="task-button task-button-primary"
          disabled={isMutating || Boolean(visibleForm)}
          onClick={openCreateForm}
          type="button"
        >
          Create task
        </button>
      </header>

      {mutationNotice && (
        <p className="task-mutation-message task-mutation-success" role="status" aria-live="polite">
          {mutationNotice}
        </p>
      )}
      {deleteError && (
        <p className="task-mutation-message task-mutation-error" role="alert" aria-live="assertive">
          {deleteError}
        </p>
      )}

      {visibleForm && (
        <TaskForm
          key={visibleForm.task ? `edit-${visibleForm.task.id}` : 'create'}
          isBusy={isMutating}
          onCancel={() => setFormState(null)}
          onSubmit={(values) => handleSaveTask(values, visibleForm.owner)}
          task={visibleForm.task}
        />
      )}

      {loadError && (
        <div className="task-list-message task-list-error" role="alert">
          <p>{loadError}</p>
          <button
            className="task-button task-button-secondary"
            disabled={isLoading}
            onClick={() => void handleRetryTasks()}
            type="button"
          >
            {isLoading ? 'Loading…' : 'Retry loading tasks'}
          </button>
        </div>
      )}

      {isLoading && !visiblePage && (
        <p className="task-list-loading" role="status" aria-live="polite">
          Loading your tasks…
        </p>
      )}
      {isLoading && visiblePage && (
        <p className="task-list-refreshing" role="status" aria-live="polite">
          Refreshing tasks…
        </p>
      )}
      {!isLoading && visiblePage && tasks.length === 0 && (
        <div className="task-empty-state" role="status">
          <h2>No tasks yet</h2>
          <p>Create a task to get started.</p>
        </div>
      )}
      {tasks.length > 0 && (
        <TaskList
          isBusy={isMutating || Boolean(visibleForm)}
          onDelete={handleDeleteTask}
          onEdit={openEditForm}
          tasks={tasks}
        />
      )}
      {visiblePage && visiblePage.totalElements > tasks.length && (
        <p className="task-partial-results" role="status">
          Showing the first {tasks.length} of {visiblePage.totalElements} tasks.
          {' '}Additional tasks are available; paging controls are not included yet.
        </p>
      )}
    </section>
  )
}

export default TasksPage
