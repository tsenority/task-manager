export function getAuthErrorMessage(error, operation) {
  if (error?.kind === 'network') {
    return 'Unable to reach the server. Check your connection and try again.'
  }
  if (error?.kind === 'protected-unauthorized') {
    return 'Your session has expired. Please sign in again.'
  }
  if (error?.kind === 'response') {
    return 'The server returned an unexpected response. Please try again.'
  }
  if (error?.status === 400) {
    return 'Please check the highlighted fields and try again.'
  }
  if (error?.status === 401) {
    return operation === 'register'
      ? 'Registration could not be completed. Please try again.'
      : 'Invalid username or password.'
  }
  if (error?.status === 409) {
    return 'An account with that username or email already exists.'
  }
  if (typeof error?.status === 'number' && error.status >= 500) {
    return 'The server could not complete your request. Please try again.'
  }
  return 'Something went wrong. Please try again.'
}
