import { API_BASE_URL } from '../config/api.js'

const apiBaseUrl = new URL(API_BASE_URL)
const apiOrigin = apiBaseUrl.origin

export class ApiError extends Error {
  constructor(message, { status = null, kind = 'http', fieldErrors = [] } = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.kind = kind
    this.fieldErrors = fieldErrors
  }
}

function resolveApiUrl(path) {
  if (typeof path !== 'string' || !path.startsWith('/api/')) {
    throw new TypeError('API requests must use a relative /api/ path.')
  }

  const url = new URL(path, apiBaseUrl)
  if (url.origin !== apiOrigin || !url.pathname.startsWith('/api/')) {
    throw new TypeError('API requests must target the configured backend API.')
  }
  return url
}

function parseFieldErrors(payload, status) {
  if ((status !== 400 && status !== 409) || !Array.isArray(payload?.fieldErrors)) {
    return []
  }

  return payload.fieldErrors
    .filter((error) =>
      error
      && typeof error.field === 'string'
      && typeof error.message === 'string'
      && error.message.length > 0,
    )
    .map(({ field, message }) => ({ field, message }))
}

function httpError(response, payload, isProtectedRequest) {
  if (response.status === 400) {
    return new ApiError(
      'Please check the submitted information and try again.',
      { status: response.status, fieldErrors: parseFieldErrors(payload, response.status) },
    )
  }
  if (response.status === 401) {
    return new ApiError(
      isProtectedRequest
        ? 'Your session has expired. Please sign in again.'
        : 'Authentication failed. Please check your credentials.',
      {
        status: response.status,
        kind: isProtectedRequest ? 'protected-unauthorized' : 'authentication',
      },
    )
  }
  if (response.status === 409) {
    return new ApiError(
      'An account with that username or email already exists.',
      { status: response.status, fieldErrors: parseFieldErrors(payload, response.status) },
    )
  }
  if (response.status >= 500) {
    return new ApiError(
      'The server could not complete your request. Please try again.',
      { status: response.status },
    )
  }
  return new ApiError(
    'The request could not be completed. Please try again.',
    { status: response.status },
  )
}

async function readPayload(response) {
  if (response.status === 204) {
    return null
  }

  const text = await response.text()
  if (!text.trim()) {
    return null
  }

  try {
    return JSON.parse(text)
  } catch {
    if (response.ok) {
      throw new ApiError('The server returned an invalid response.', { kind: 'response' })
    }
    return null
  }
}

export const apiClient = {
  async request(path, { method = 'GET', body, session, onUnauthorized, signal } = {}) {
    const url = resolveApiUrl(path)
    const isProtectedRequest = session !== undefined && session !== null

    if (
      isProtectedRequest
      && (
        typeof session.accessToken !== 'string'
        || !session.accessToken
        || !Number.isFinite(session.expiresAt)
      )
    ) {
      onUnauthorized?.(session.id)
      throw new ApiError('Please sign in to continue.', {
        status: 401,
        kind: 'unauthorized',
      })
    }

    if (isProtectedRequest && Date.now() >= session.expiresAt) {
      onUnauthorized?.(session.id)
      throw new ApiError('Your session has expired. Please sign in again.', {
        status: 401,
        kind: 'unauthorized',
      })
    }

    const headers = new Headers({ Accept: 'application/json, application/problem+json' })
    if (body !== undefined) {
      headers.set('Content-Type', 'application/json')
    }
    if (isProtectedRequest) {
      headers.set('Authorization', `Bearer ${session.accessToken}`)
    }

    let response
    try {
      response = await fetch(url, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
        credentials: 'omit',
        signal,
      })
    } catch (error) {
      if (error?.name === 'AbortError') {
        throw error
      }
      throw new ApiError(
        'Unable to reach the server. Check your connection and try again.',
        { kind: 'network' },
      )
    }

    if (response.status === 401 && isProtectedRequest) {
      onUnauthorized?.(session.id)
    }

    let payload
    try {
      payload = await readPayload(response)
    } catch (error) {
      if (error instanceof ApiError || error?.name === 'AbortError') {
        throw error
      }
      throw new ApiError(
        'Unable to reach the server. Check your connection and try again.',
        { kind: 'network' },
      )
    }
    if (!response.ok) {
      throw httpError(response, payload, isProtectedRequest)
    }
    return payload
  },
}
