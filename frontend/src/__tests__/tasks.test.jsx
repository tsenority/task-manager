import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import {
  installApiMock,
  jsonResponse,
  task,
  taskPage,
} from '../test/apiMocks.js'
import { renderApp } from '../test/renderApp.jsx'

async function openTasks(user, initialTasks = [], overrides = {}) {
  const fetchMock = installApiMock({
    'GET /api/tasks': () => jsonResponse(taskPage(initialTasks)),
    ...overrides,
  })
  renderApp('/login')
  await user.type(screen.getByLabelText('Username'), 'test-user')
  await user.type(screen.getByLabelText('Password'), 'correct-password')
  await user.click(screen.getByRole('button', { name: 'Log in' }))
  await screen.findByRole('heading', { name: 'Dashboard' })
  await user.click(screen.getByRole('link', { name: 'Tasks' }))
  await screen.findByRole('heading', { name: 'Tasks' })
  await waitFor(() => {
    expect(screen.queryByText('Loading your tasks…')).not.toBeInTheDocument()
  })
  return fetchMock
}

function getTaskRequests(fetchMock) {
  return fetchMock.mock.calls
    .map(([input, init = {}]) => ({
      url: new URL(input),
      init,
    }))
    .filter(({ url }) => (
      url.pathname === '/api/tasks' || url.pathname.startsWith('/api/tasks/')
    ))
}

describe('task management', () => {
  it('shows task validation errors and does not create an invalid task', async () => {
    const user = userEvent.setup()
    const fetchMock = await openTasks(user)

    await user.click(screen.getByRole('button', { name: 'Create task' }))
    const form = screen.getByRole('region', { name: 'Create task' })
    await user.click(within(form).getByRole('button', { name: 'Create task' }))

    expect(screen.getByText('Title must not be blank.')).toBeInTheDocument()
    expect(getTaskRequests(fetchMock).some(({ init }) => init.method === 'POST'))
      .toBe(false)
  })

  it('creates a task and shows the updated list', async () => {
    const user = userEvent.setup()
    const tasks = []
    const fetchMock = await openTasks(user, [], {
      'GET /api/tasks': () => jsonResponse(taskPage(tasks)),
      'POST /api/tasks': ({ init }) => {
        const values = JSON.parse(init.body)
        tasks.push({ ...values, id: 55 })
        return jsonResponse(tasks[0], 201)
      },
    })

    await user.click(screen.getByRole('button', { name: 'Create task' }))
    const form = screen.getByRole('region', { name: 'Create task' })
    await user.type(within(form).getByLabelText('Title'), 'Prepare release notes')
    await user.click(within(form).getByRole('button', { name: 'Create task' }))

    expect(await screen.findByRole('heading', { name: 'Prepare release notes' }))
      .toBeInTheDocument()
    expect(await screen.findByText('Task created successfully.'))
      .toHaveAttribute('role', 'status')
    const createRequest = getTaskRequests(fetchMock)
      .find(({ init }) => init.method === 'POST')
    expect(JSON.parse(createRequest.init.body)).toEqual({
      title: 'Prepare release notes',
      description: null,
      status: 'TODO',
      priority: 'MEDIUM',
      dueDate: null,
    })
  })

  it('updates an existing task and renders the changed title', async () => {
    const user = userEvent.setup()
    const tasks = [{ ...task }]
    const fetchMock = await openTasks(user, tasks, {
      'GET /api/tasks': () => jsonResponse(taskPage(tasks)),
      'PUT /api/tasks/41': ({ init }) => {
        Object.assign(tasks[0], JSON.parse(init.body))
        return jsonResponse(tasks[0])
      },
    })

    await user.click(screen.getByRole('button', { name: 'Edit Review project plan' }))
    const form = screen.getByRole('region', { name: 'Edit task' })
    const titleInput = within(form).getByLabelText('Title')
    await user.clear(titleInput)
    await user.type(titleInput, 'Review revised project plan')
    await user.click(within(form).getByRole('button', { name: 'Save changes' }))

    expect(await screen.findByRole('heading', {
      name: 'Review revised project plan',
    })).toBeInTheDocument()
    expect(getTaskRequests(fetchMock).some(({ url, init }) => (
      url.pathname === '/api/tasks/41' && init.method === 'PUT'
    ))).toBe(true)
  })

  it('deletes a task after confirmation', async () => {
    const user = userEvent.setup()
    const tasks = [{ ...task }]
    const fetchMock = await openTasks(user, tasks, {
      'GET /api/tasks': () => jsonResponse(taskPage(tasks)),
      'DELETE /api/tasks/41': () => {
        tasks.splice(0, 1)
        return jsonResponse(null, 204)
      },
    })
    vi.spyOn(window, 'confirm').mockReturnValue(true)

    await user.click(screen.getByRole('button', { name: 'Delete Review project plan' }))

    expect(await screen.findByRole('heading', { name: 'No tasks yet' }))
      .toBeInTheDocument()
    expect(window.confirm).toHaveBeenCalledWith(
      'Delete "Review project plan"? This action cannot be undone.',
    )
    expect(getTaskRequests(fetchMock).some(({ url, init }) => (
      url.pathname === '/api/tasks/41' && init.method === 'DELETE'
    ))).toBe(true)
  })

  it('keeps the task when deletion is cancelled', async () => {
    const user = userEvent.setup()
    const fetchMock = await openTasks(user, [{ ...task }])
    vi.spyOn(window, 'confirm').mockReturnValue(false)

    await user.click(screen.getByRole('button', { name: 'Delete Review project plan' }))

    expect(screen.getByRole('heading', { name: 'Review project plan' }))
      .toBeInTheDocument()
    expect(getTaskRequests(fetchMock).some(({ init }) => init.method === 'DELETE'))
      .toBe(false)
  })

  it('retries a failed task-list request', async () => {
    const user = userEvent.setup()
    let attempts = 0
    const fetchMock = await openTasks(user, [], {
      'GET /api/tasks': () => {
        attempts += 1
        return attempts === 1
          ? jsonResponse({ message: 'Unavailable' }, 503)
          : jsonResponse(taskPage([{ ...task }]))
      },
    })
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'The server could not complete your request.',
    )

    await user.click(screen.getByRole('button', { name: 'Retry loading tasks' }))

    expect(await screen.findByRole('heading', { name: 'Review project plan' }))
      .toBeInTheDocument()
    expect(attempts).toBe(2)
    expect(fetchMock.mock.calls.some(([input]) => (
      new URL(input).pathname === '/api/tasks'
    ))).toBe(true)
  })

  it('sends debounced search and combined status and priority filters', async () => {
    const user = userEvent.setup()
    const matchingTask = {
      ...task,
      title: 'Alpha task',
      status: 'IN_PROGRESS',
      priority: 'HIGH',
    }
    const fetchMock = await openTasks(user, [], {
      'GET /api/tasks': ({ url }) => {
        const matches = url.searchParams.get('search') === 'alpha'
          && url.searchParams.get('status') === 'IN_PROGRESS'
          && url.searchParams.get('priority') === 'HIGH'
        return jsonResponse(taskPage(matches ? [matchingTask] : [], {
          size: Number(url.searchParams.get('size')),
        }))
      },
    })

    await user.type(screen.getByLabelText('Search tasks'), 'alpha')
    await user.selectOptions(screen.getByLabelText('Status'), 'IN_PROGRESS')
    await user.selectOptions(screen.getByLabelText('Priority'), 'HIGH')
    await user.selectOptions(screen.getByLabelText('Sort by'), 'title')
    await user.selectOptions(screen.getByLabelText('Sort direction'), 'asc')
    await user.selectOptions(screen.getByLabelText('Tasks per page'), '10')

    await waitFor(() => {
      const request = getTaskRequests(fetchMock).at(-1)
      expect(request.url.searchParams.get('search')).toBe('alpha')
      expect(request.url.searchParams.get('status')).toBe('IN_PROGRESS')
      expect(request.url.searchParams.get('priority')).toBe('HIGH')
      expect(request.url.searchParams.get('sortBy')).toBe('title')
      expect(request.url.searchParams.get('direction')).toBe('asc')
      expect(request.url.searchParams.get('page')).toBe('0')
      expect(request.url.searchParams.get('size')).toBe('10')
    })
    expect(await screen.findByRole('heading', { name: 'Alpha task' }))
      .toBeInTheDocument()
    const protectedRequest = getTaskRequests(fetchMock).at(-1)
    expect(new Headers(protectedRequest.init.headers).get('Authorization'))
      .toBe('Bearer test-access-token')
  })

  it('loads the next page when pagination is used', async () => {
    const user = userEvent.setup()
    const firstPage = Array.from({ length: 20 }, (_, index) => ({
      ...task,
      id: index + 1,
      title: `Task ${index + 1}`,
    }))
    const secondPageTask = { ...task, id: 21, title: 'Task 21' }
    const fetchMock = await openTasks(user, firstPage, {
      'GET /api/tasks': ({ url }) => (
        url.searchParams.get('page') === '1'
          ? jsonResponse(taskPage([secondPageTask], {
              page: 1,
              totalElements: 21,
              totalPages: 2,
            }))
          : jsonResponse(taskPage(firstPage, {
              totalElements: 21,
              totalPages: 2,
            }))
      ),
    })

    expect(screen.getByRole('heading', { name: 'Task 1' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Next' }))

    expect(await screen.findByRole('heading', { name: 'Task 21' }))
      .toBeInTheDocument()
    expect(screen.getByText('Page 2 of 2')).toBeInTheDocument()
    expect(getTaskRequests(fetchMock).at(-1).url.searchParams.get('page')).toBe('1')
  })
})
