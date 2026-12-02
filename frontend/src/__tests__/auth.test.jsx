import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, useNavigate } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { AuthProvider } from '../context/AuthContext.jsx'
import { installApiMock, statistics } from '../test/apiMocks.js'
import { renderApp } from '../test/renderApp.jsx'

describe('authentication', () => {
  it('shows login validation errors without sending a request', async () => {
    const user = userEvent.setup()
    const fetchMock = installApiMock()
    renderApp('/login')

    await user.click(screen.getByRole('button', { name: 'Log in' }))

    expect(screen.getByText('Username is required.')).toBeInTheDocument()
    expect(screen.getByText('Password is required.')).toBeInTheDocument()
    expect(screen.getByLabelText('Username')).toHaveFocus()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('validates registration fields before making an API request', async () => {
    const user = userEvent.setup()
    const fetchMock = installApiMock()
    renderApp('/register')

    await user.type(screen.getByLabelText('Username'), 'ab')
    await user.type(screen.getByLabelText('Email'), 'invalid-email')
    await user.type(screen.getByLabelText('Password'), 'short')
    await user.type(screen.getByLabelText('Confirm password'), 'different')
    await user.click(screen.getByRole('button', { name: 'Create account' }))

    expect(screen.getByText('Username must be at least 3 characters.')).toBeInTheDocument()
    expect(screen.getByText('Enter a valid email address.')).toBeInTheDocument()
    expect(screen.getByText('Password must contain at least 8 characters.')).toBeInTheDocument()
    expect(screen.getByText('Passwords do not match.')).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('logs in and renders the authenticated dashboard', async () => {
    const user = userEvent.setup()
    const fetchMock = installApiMock({
      'GET /api/tasks/statistics': () => jsonResponse(statistics),
    })
    renderApp('/login')

    await user.type(screen.getByLabelText('Username'), 'test-user')
    await user.type(screen.getByLabelText('Password'), 'correct-password')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeInTheDocument()
    expect(await screen.findByRole('progressbar', {
      name: 'Overall task completion',
    })).toHaveAttribute('value', '33.33')
    const loginCall = fetchMock.mock.calls.find(([input]) => (
      new URL(input).pathname === '/api/auth/login'
    ))
    const statisticsCall = fetchMock.mock.calls.find(([input]) => (
      new URL(input).pathname === '/api/tasks/statistics'
    ))
    expect(JSON.parse(loginCall[1].body)).toEqual({
      username: 'test-user',
      password: 'correct-password',
    })
    expect(new Headers(loginCall[1].headers).get('Authorization')).toBeNull()
    expect(new Headers(statisticsCall[1].headers).get('Authorization'))
      .toBe('Bearer test-access-token')
  })

  it('shows an error when login is rejected', async () => {
    const user = userEvent.setup()
    installApiMock({
      'POST /api/auth/login': () => jsonResponse({}, 401),
    })
    renderApp('/login')

    await user.type(screen.getByLabelText('Username'), 'test-user')
    await user.type(screen.getByLabelText('Password'), 'wrong-password')
    await user.click(screen.getByRole('button', { name: 'Log in' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Invalid username or password.',
    )
    expect(screen.getByRole('heading', { name: 'Login' })).toBeInTheDocument()
  })

  it('redirects an unauthenticated visitor from a protected route', async () => {
    installApiMock()
    renderApp('/tasks')

    expect(await screen.findByRole('heading', { name: 'Login' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Tasks' })).not.toBeInTheDocument()
  })

  it('redirects an authenticated visitor away from guest-only registration', async () => {
    const user = userEvent.setup()
    installApiMock({
      'GET /api/tasks/statistics': () => jsonResponse(statistics),
    })

    function AppWithRegistrationNavigation() {
      const navigate = useNavigate()
      return (
        <>
          <button onClick={() => navigate('/register')} type="button">
            Open registration
          </button>
          <App />
        </>
      )
    }

    render(
      <MemoryRouter initialEntries={['/login']}>
        <AuthProvider>
          <AppWithRegistrationNavigation />
        </AuthProvider>
      </MemoryRouter>,
    )
    await user.type(screen.getByLabelText('Username'), 'test-user')
    await user.type(screen.getByLabelText('Password'), 'correct-password')
    await user.click(screen.getByRole('button', { name: 'Log in' }))
    await screen.findByRole('heading', { name: 'Dashboard' })
    await user.click(screen.getByRole('button', { name: 'Open registration' }))

    expect(screen.getByRole('heading', { name: 'Dashboard' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Register' })).not.toBeInTheDocument()
  })

  it('logs out and returns the user to the login page', async () => {
    const user = userEvent.setup()
    installApiMock({
      'GET /api/tasks/statistics': () => jsonResponse(statistics),
    })
    renderApp('/login')

    await user.type(screen.getByLabelText('Username'), 'test-user')
    await user.type(screen.getByLabelText('Password'), 'correct-password')
    await user.click(screen.getByRole('button', { name: 'Log in' }))
    await screen.findByRole('heading', { name: 'Dashboard' })
    await user.click(screen.getByRole('button', { name: 'Log out' }))

    expect(await screen.findByRole('heading', { name: 'Login' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Login' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Log out' })).not.toBeInTheDocument()
  })
})

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}
