import { vi } from 'vitest'

export const loginResponse = {
  id: 1,
  username: 'test-user',
  email: 'test@example.com',
  accessToken: 'test-access-token',
  tokenType: 'Bearer',
  expiresIn: 3600,
}

export const task = {
  id: 41,
  title: 'Review project plan',
  description: 'Check the upcoming milestones.',
  status: 'TODO',
  priority: 'HIGH',
  dueDate: '2027-01-15',
}

export const statistics = {
  totalTasks: 3,
  completedTasks: 1,
  pendingTasks: 1,
  inProgressTasks: 1,
  overdueTasks: 1,
  highPriorityTasks: 1,
  completionRate: 33.33,
}

export function taskPage(content = [], {
  page = 0,
  size = 20,
  totalElements = content.length,
  totalPages = totalElements === 0 ? 0 : Math.ceil(totalElements / size),
} = {}) {
  return {
    content,
    page,
    size,
    totalElements,
    totalPages,
    numberOfElements: content.length,
    first: page === 0,
    last: totalPages === 0 || page >= totalPages - 1,
  }
}

export function jsonResponse(body, status = 200) {
  if (status === 204) {
    return new Response(null, { status })
  }
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

export function installApiMock(overrides = {}) {
  const handlers = {
    'POST /api/auth/login': () => jsonResponse(loginResponse),
    'POST /api/auth/register': () => jsonResponse({ id: 1 }, 201),
    'GET /api/tasks/statistics': () => jsonResponse(statistics),
    'GET /api/tasks': () => jsonResponse(taskPage()),
    'POST /api/tasks': () => jsonResponse(task, 201),
    'PUT /api/tasks/41': () => jsonResponse(task),
    'DELETE /api/tasks/41': () => jsonResponse(null, 204),
    ...overrides,
  }

  const fetchMock = vi.fn(async (input, init = {}) => {
    const url = new URL(input)
    const method = (init.method ?? 'GET').toUpperCase()
    const handler = handlers[`${method} ${url.pathname}`]
    if (!handler) {
      throw new Error(`Unexpected API request: ${method} ${url.pathname}`)
    }
    return handler({ url, init })
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}
