export function getTaskErrorMessage(error) {
  if (error?.kind === 'network') {
    return 'Unable to reach the server. Check your connection and try again.'
  }
  if (error?.kind === 'response') {
    return 'The server returned an unexpected response. Please try again.'
  }
  if (error?.status === 400) {
    return 'Please check the task details and try again.'
  }
  if (error?.status === 401 || error?.kind === 'protected-unauthorized') {
    return 'Your session has expired. Please sign in again.'
  }
  if (error?.status === 404) {
    return 'This task is no longer available. Refresh the list and try again.'
  }
  if (error?.status >= 500) {
    return 'The server could not complete your request. Please try again.'
  }
  if (error?.kind === 'busy') {
    return 'Another task change is already in progress. Please wait and try again.'
  }
  return 'The task request could not be completed. Please try again.'
}
