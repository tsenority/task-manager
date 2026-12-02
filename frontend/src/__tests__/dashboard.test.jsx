import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import {
  installApiMock,
  jsonResponse,
  statistics,
} from '../test/apiMocks.js'
import { renderApp } from '../test/renderApp.jsx'

async function loginToDashboard(user) {
  renderApp('/login')
  await user.type(screen.getByLabelText('Username'), 'test-user')
  await user.type(screen.getByLabelText('Password'), 'correct-password')
  await user.click(screen.getByRole('button', { name: 'Log in' }))
  await screen.findByRole('heading', { name: 'Dashboard' })
}

describe('dashboard', () => {
  it('renders task totals, status counts, and completion progress', async () => {
    const user = userEvent.setup()
    installApiMock()
    await loginToDashboard(user)

    expect(await screen.findByRole('heading', { name: 'Total tasks' }))
      .toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Completed' }).parentElement)
      .toHaveTextContent('1')
    expect(screen.getByRole('heading', { name: 'Overdue' }).parentElement)
      .toHaveTextContent('1')
    expect(screen.getByRole('progressbar', { name: 'Overall task completion' }))
      .toHaveAttribute('value', '33.33')
    expect(screen.getByRole('list', { name: 'Task status counts' }))
      .toHaveTextContent('To do1')
  })

  it('shows the empty-account message when statistics contain no tasks', async () => {
    const user = userEvent.setup()
    installApiMock({
      'GET /api/tasks/statistics': () => jsonResponse({
        totalTasks: 0,
        completedTasks: 0,
        pendingTasks: 0,
        inProgressTasks: 0,
        overdueTasks: 0,
        highPriorityTasks: 0,
        completionRate: 0,
      }),
    })
    await loginToDashboard(user)

    expect(await screen.findByRole('heading', { name: 'No tasks yet' }))
      .toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Go to tasks' })).toHaveAttribute('href', '/tasks')
    expect(screen.getByRole('heading', { name: 'Total tasks' }).parentElement)
      .toHaveTextContent('0')
  })

  it('recovers from an initial statistics failure using Retry', async () => {
    const user = userEvent.setup()
    let attempts = 0
    installApiMock({
      'GET /api/tasks/statistics': () => {
        attempts += 1
        return attempts === 1
          ? jsonResponse({ message: 'Unavailable' }, 503)
          : jsonResponse(statistics)
      },
    })
    await loginToDashboard(user)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'The server could not load dashboard statistics.',
    )
    await user.click(screen.getByRole('button', { name: 'Retry' }))

    expect(await screen.findByRole('heading', { name: 'Total tasks' }))
      .toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(attempts).toBe(2)
  })

  it('warns when refreshed statistics are stale and clears the warning after recovery', async () => {
    const user = userEvent.setup()
    let attempts = 0
    const updatedStatistics = { ...statistics, totalTasks: 4, pendingTasks: 2 }
    installApiMock({
      'GET /api/tasks/statistics': () => {
        attempts += 1
        if (attempts === 2) {
          return jsonResponse({ message: 'Unavailable' }, 503)
        }
        return jsonResponse(attempts === 1 ? statistics : updatedStatistics)
      },
    })
    await loginToDashboard(user)
    await screen.findByRole('heading', { name: 'Total tasks' })

    await user.click(screen.getByRole('button', { name: 'Refresh' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'These statistics are from the last successful load and may be out of date.',
    )
    expect(screen.getByRole('heading', { name: 'Total tasks' }).parentElement)
      .toHaveTextContent('3')
    await user.click(screen.getByRole('button', { name: 'Retry refresh' }))

    await waitFor(() => {
      expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    })
    expect(screen.getByRole('heading', { name: 'Total tasks' }).parentElement)
      .toHaveTextContent('4')
    expect(attempts).toBe(3)
  })

  it('expires the authenticated session after a protected API response is unauthorized', async () => {
    const user = userEvent.setup()
    installApiMock({
      'GET /api/tasks/statistics': () => jsonResponse({}, 401),
    })

    await loginToDashboard(user)

    expect(await screen.findByRole('heading', { name: 'Login' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Log out' })).not.toBeInTheDocument()
  })
})
