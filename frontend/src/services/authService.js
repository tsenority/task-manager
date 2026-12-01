import { apiClient } from '../api/apiClient.js'

export function register({ username, email, password }) {
  return apiClient.request('/api/auth/register', {
    method: 'POST',
    body: { username, email, password },
  })
}

export function login({ username, password }) {
  return apiClient.request('/api/auth/login', {
    method: 'POST',
    body: { username, password },
  })
}
