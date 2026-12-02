import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/apiClient.js'
import CompletionProgress from '../components/dashboard/CompletionProgress.jsx'
import StatisticCard from '../components/dashboard/StatisticCard.jsx'
import TaskStatusChart from '../components/dashboard/TaskStatusChart.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { getTaskStatistics } from '../services/taskService.js'
import './DashboardPage.css'

const COUNT_FIELDS = [
  'totalTasks',
  'completedTasks',
  'pendingTasks',
  'inProgressTasks',
  'overdueTasks',
  'highPriorityTasks',
]

function isValidStatistics(response) {
  if (
    !response
    || !COUNT_FIELDS.every((field) =>
      Number.isSafeInteger(response[field]) && response[field] >= 0,
    )
    || typeof response.completionRate !== 'number'
    || !Number.isFinite(response.completionRate)
    || response.completionRate < 0
    || response.completionRate > 100
  ) {
    return false
  }

  return response.pendingTasks + response.inProgressTasks + response.completedTasks
    === response.totalTasks
}

function dashboardErrorMessage(error) {
  if (error?.kind === 'network') {
    return 'Unable to reach the server. Check your connection and try again.'
  }
  if (error?.kind === 'response') {
    return 'The server returned unexpected dashboard data. Please try again.'
  }
  if (error?.status >= 500) {
    return 'The server could not load dashboard statistics. Please try again.'
  }
  return 'Dashboard statistics could not be loaded. Please try again.'
}

function DashboardPage() {
  const { requestProtected, user } = useAuth()
  const [statisticsEntry, setStatisticsEntry] = useState(null)
  const [isLoading, setIsLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const currentUserRef = useRef(user)
  const requestIdRef = useRef(0)
  const requestControllerRef = useRef(null)
  currentUserRef.current = user

  const loadStatistics = useCallback(async (owner) => {
    if (!owner || currentUserRef.current !== owner) {
      return false
    }

    requestControllerRef.current?.abort()
    const controller = new AbortController()
    const requestId = ++requestIdRef.current
    requestControllerRef.current = controller
    setIsLoading(true)

    const isCurrentRequest = () => (
      !controller.signal.aborted
      && requestId === requestIdRef.current
      && currentUserRef.current === owner
    )

    try {
      const response = await getTaskStatistics(requestProtected, {
        signal: controller.signal,
      })
      if (!isCurrentRequest()) {
        return false
      }
      if (!isValidStatistics(response)) {
        throw new ApiError('The server returned invalid dashboard statistics.', {
          kind: 'response',
        })
      }

      setStatisticsEntry({ owner, response })
      setLoadError('')
      return true
    } catch (error) {
      if (!isCurrentRequest()) {
        return false
      }
      if (error?.status === 401 || error?.kind === 'protected-unauthorized') {
        return false
      }
      setLoadError(dashboardErrorMessage(error))
      return false
    } finally {
      if (
        isCurrentRequest()
        && requestId === requestIdRef.current
      ) {
        requestControllerRef.current = null
        setIsLoading(false)
      }
    }
  }, [requestProtected])

  useEffect(() => {
    setStatisticsEntry(null)
    setLoadError('')
    if (!user) {
      setIsLoading(false)
      return undefined
    }

    void loadStatistics(user)
    return () => {
      requestIdRef.current += 1
      requestControllerRef.current?.abort()
      requestControllerRef.current = null
    }
  }, [user, loadStatistics])

  const statistics = statisticsEntry?.owner === user
    ? statisticsEntry.response
    : null
  const statisticCards = statistics
    ? [
        { label: 'Total tasks', value: statistics.totalTasks, tone: 'total' },
        { label: 'Completed', value: statistics.completedTasks, tone: 'completed' },
        { label: 'Pending', value: statistics.pendingTasks, tone: 'pending' },
        { label: 'In progress', value: statistics.inProgressTasks, tone: 'in-progress' },
        { label: 'Overdue', value: statistics.overdueTasks, tone: 'overdue' },
        { label: 'High priority', value: statistics.highPriorityTasks, tone: 'high-priority' },
      ]
    : []

  return (
    <section className="dashboard-page" aria-labelledby="dashboard-title">
      <header className="dashboard-header">
        <div>
          <p className="dashboard-eyebrow">Task Manager</p>
          <h1 id="dashboard-title">Dashboard</h1>
          <p className="dashboard-description">
            A snapshot of your tasks and progress.
          </p>
        </div>
        <button
          className="dashboard-button dashboard-button-primary"
          disabled={isLoading || !user}
          onClick={() => void loadStatistics(user)}
          type="button"
        >
          {isLoading ? 'Refreshing…' : 'Refresh'}
        </button>
      </header>

      {isLoading && !statistics && (
        <p className="dashboard-loading" role="status" aria-live="polite">
          Loading your dashboard statistics…
        </p>
      )}

      {loadError && (
        <div
          className={`dashboard-error${statistics ? ' dashboard-stale-warning' : ''}`}
          role="alert"
        >
          <p>
            {statistics
              ? `Dashboard refresh failed. These statistics are from the last successful load and may be out of date. ${loadError}`
              : loadError}
          </p>
          <button
            className="dashboard-button dashboard-button-secondary"
            disabled={isLoading}
            onClick={() => void loadStatistics(user)}
            type="button"
          >
            {statistics ? 'Retry refresh' : 'Retry'}
          </button>
        </div>
      )}

      {statistics && (
        <>
          {statistics.totalTasks === 0 && (
            <div className="dashboard-empty" role="status">
              <div>
                <h2>No tasks yet</h2>
                <p>Create a task to see your progress here.</p>
              </div>
              <Link className="dashboard-button dashboard-button-secondary" to="/tasks">
                Go to tasks
              </Link>
            </div>
          )}

          <section className="dashboard-stat-grid" aria-label="Task statistics">
            {statisticCards.map((card) => (
              <StatisticCard
                key={card.label}
                label={card.label}
                tone={card.tone}
                value={card.value}
              />
            ))}
          </section>

          <div className="dashboard-detail-grid">
            <TaskStatusChart statistics={statistics} />
            <CompletionProgress completionRate={statistics.completionRate} />
          </div>
        </>
      )}
    </section>
  )
}

export default DashboardPage
