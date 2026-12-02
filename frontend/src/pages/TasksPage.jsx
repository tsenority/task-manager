import { useCallback, useEffect, useRef, useState } from 'react'
import { ApiError } from '../api/apiClient.js'
import TaskForm from '../components/tasks/TaskForm.jsx'
import TaskControls from '../components/tasks/TaskControls.jsx'
import TaskList from '../components/tasks/TaskList.jsx'
import TaskPagination from '../components/tasks/TaskPagination.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { getTaskErrorMessage } from '../services/taskErrors.js'
import {
  createTask,
  deleteTask,
  getTasks,
  updateTask,
} from '../services/taskService.js'
import '../components/tasks/TasksPage.css'

const DEFAULT_QUERY = {
  search: '',
  status: '',
  priority: '',
  sortBy: 'createdAt',
  direction: 'desc',
  page: 0,
  size: 20,
}

function sameQuery(left, right) {
  return Object.keys(DEFAULT_QUERY).every((key) => left[key] === right[key])
}

function isValidTaskPage(response, query) {
  return response
    && Array.isArray(response.content)
    && response.content.length <= query.size
    && Number.isFinite(response.page)
    && response.page === query.page
    && Number.isFinite(response.size)
    && response.size === query.size
    && Number.isFinite(response.totalElements)
    && response.totalElements >= response.content.length
    && Number.isFinite(response.totalPages)
    && response.totalPages >= 0
    && response.numberOfElements === response.content.length
    && typeof response.first === 'boolean'
    && typeof response.last === 'boolean'
}

function TasksPage() {
  const { requestProtected, user } = useAuth()
  const [query, setQuery] = useState(DEFAULT_QUERY)
  const [searchInput, setSearchInput] = useState('')
  const [taskPage, setTaskPage] = useState(null)
  const [isLoading, setIsLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [formState, setFormState] = useState(null)
  const [isMutating, setIsMutating] = useState(false)
  const [mutationNotice, setMutationNotice] = useState('')
  const [mutationRefreshPending, setMutationRefreshPending] = useState(false)
  const [deleteError, setDeleteError] = useState('')
  const currentUserRef = useRef(user)
  const queryRef = useRef(DEFAULT_QUERY)
  const isMountedRef = useRef(false)
  const loadRequestIdRef = useRef(0)
  const loadControllerRef = useRef(null)
  const searchTimerRef = useRef(null)
  const mutationOwnersRef = useRef(new Set())
  currentUserRef.current = user

  const refreshTasks = useCallback(async (owner, requestedQuery) => {
    if (
      !isMountedRef.current
      || !owner
      || currentUserRef.current !== owner
      || !sameQuery(queryRef.current, requestedQuery)
    ) {
      return false
    }

    loadControllerRef.current?.abort()
    const controller = new AbortController()
    const requestId = ++loadRequestIdRef.current
    loadControllerRef.current = controller
    setIsLoading(true)
    setLoadError('')

    const isCurrentRequest = () => (
      isMountedRef.current
      && !controller.signal.aborted
      && requestId === loadRequestIdRef.current
      && currentUserRef.current === owner
      && sameQuery(queryRef.current, requestedQuery)
    )

    try {
      const response = await getTasks(requestProtected, requestedQuery, {
        signal: controller.signal,
      })
      if (!isCurrentRequest()) {
        return false
      }
      if (!isValidTaskPage(response, requestedQuery)) {
        throw new ApiError('The server returned an invalid task page.', { kind: 'response' })
      }

      const lastValidPage = Math.max(response.totalPages - 1, 0)
      if (requestedQuery.page > lastValidPage) {
        const correctedQuery = { ...requestedQuery, page: lastValidPage }
        queryRef.current = correctedQuery
        setQuery(correctedQuery)
        return await refreshTasks(owner, correctedQuery)
      }

      setTaskPage({ owner, query: requestedQuery, response })
      return true
    } catch (error) {
      if (!isCurrentRequest()) {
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
        && sameQuery(queryRef.current, requestedQuery)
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
    if (searchTimerRef.current !== null) {
      clearTimeout(searchTimerRef.current)
      searchTimerRef.current = null
    }

    const initialQuery = { ...DEFAULT_QUERY }
    queryRef.current = initialQuery
    setQuery(initialQuery)
    setSearchInput('')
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

    void refreshTasks(user, initialQuery)
    return () => {
      if (searchTimerRef.current !== null) {
        clearTimeout(searchTimerRef.current)
        searchTimerRef.current = null
      }
      loadRequestIdRef.current += 1
      loadControllerRef.current?.abort()
      loadControllerRef.current = null
    }
  }, [user, refreshTasks])

  const visiblePage = (
    taskPage?.owner === user && sameQuery(taskPage.query, query)
      ? taskPage.response
      : null
  )
  const visibleForm = formState?.owner === user ? formState : null
  const tasks = visiblePage?.content ?? []
  const hasActiveSearchOrFilter = Boolean(
    query.search || query.status || query.priority,
  )

  function applyQuery(nextQuery, owner = user) {
    if (
      !owner
      || currentUserRef.current !== owner
      || sameQuery(queryRef.current, nextQuery)
    ) {
      return
    }
    queryRef.current = nextQuery
    setQuery(nextQuery)
    void refreshTasks(owner, nextQuery)
  }

  function handleSearchChange(value) {
    setSearchInput(value)
    if (searchTimerRef.current !== null) {
      clearTimeout(searchTimerRef.current)
    }

    const owner = user
    searchTimerRef.current = setTimeout(() => {
      searchTimerRef.current = null
      if (!owner || currentUserRef.current !== owner) {
        return
      }
      applyQuery({
        ...queryRef.current,
        search: value.trim(),
        page: 0,
      }, owner)
    }, 300)
  }

  function handleResetSearchAndFilters() {
    if (searchTimerRef.current !== null) {
      clearTimeout(searchTimerRef.current)
      searchTimerRef.current = null
    }
    setSearchInput('')
    applyQuery({
      ...queryRef.current,
      search: '',
      status: '',
      priority: '',
      page: 0,
    })
  }

  function handleFilterChange(key, value) {
    applyQuery({
      ...queryRef.current,
      [key]: value,
      page: 0,
    })
  }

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
      const refreshed = await refreshTasks(owner, queryRef.current)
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
      const refreshed = await refreshTasks(owner, queryRef.current)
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
    const refreshed = await refreshTasks(owner, queryRef.current)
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

      {user && (
        <TaskControls
          onPageSizeChange={(size) => handleFilterChange('size', size)}
          onPriorityChange={(priority) => handleFilterChange('priority', priority)}
          onReset={handleResetSearchAndFilters}
          onSearchChange={handleSearchChange}
          onSortByChange={(sortBy) => handleFilterChange('sortBy', sortBy)}
          onSortDirectionChange={(direction) => handleFilterChange('direction', direction)}
          onStatusChange={(status) => handleFilterChange('status', status)}
          pageSize={query.size}
          priority={query.priority}
          search={searchInput}
          sortBy={query.sortBy}
          sortDirection={query.direction}
          status={query.status}
        />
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
      {visiblePage && (
        <p className="task-result-count" role="status" aria-live="polite">
          {visiblePage.totalElements} matching {visiblePage.totalElements === 1 ? 'task' : 'tasks'}
        </p>
      )}
      {!isLoading && visiblePage && tasks.length === 0 && (
        <div className="task-empty-state" role="status">
          <h2>{hasActiveSearchOrFilter ? 'No matching tasks' : 'No tasks yet'}</h2>
          <p>
            {hasActiveSearchOrFilter
              ? 'Try changing your search or filters.'
              : 'Create a task to get started.'}
          </p>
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
      {visiblePage && (
        <TaskPagination
          isLoading={isLoading}
          onPageChange={(page) => applyQuery({ ...queryRef.current, page })}
          page={visiblePage}
        />
      )}
    </section>
  )
}

export default TasksPage
