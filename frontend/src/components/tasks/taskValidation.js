export const TASK_STATUS_OPTIONS = [
  { value: 'TODO', label: 'To do' },
  { value: 'IN_PROGRESS', label: 'In progress' },
  { value: 'COMPLETED', label: 'Completed' },
]

export const TASK_PRIORITY_OPTIONS = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High' },
]

function isValidIsoDate(value) {
  if (!value) {
    return true
  }

  const match = /^(\d{4})-(\d{2})-(\d{2})$/u.exec(value)
  if (!match) {
    return false
  }

  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  const leapYear = year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0)
  const daysInMonth = [
    31,
    leapYear ? 29 : 28,
    31,
    30,
    31,
    30,
    31,
    31,
    30,
    31,
    30,
    31,
  ]

  return month >= 1
    && month <= 12
    && day >= 1
    && day <= daysInMonth[month - 1]
}

export function validateTask(values) {
  const errors = {}
  const statuses = TASK_STATUS_OPTIONS.map(({ value }) => value)
  const priorities = TASK_PRIORITY_OPTIONS.map(({ value }) => value)

  if (!values.title.trim()) {
    errors.title = 'Title must not be blank.'
  } else if (values.title.length > 100) {
    errors.title = 'Title must not exceed 100 characters.'
  }

  if (values.description.length > 500) {
    errors.description = 'Description must not exceed 500 characters.'
  }
  if (!statuses.includes(values.status)) {
    errors.status = 'Choose a valid task status.'
  }
  if (!priorities.includes(values.priority)) {
    errors.priority = 'Choose a valid task priority.'
  }
  if (!isValidIsoDate(values.dueDate)) {
    errors.dueDate = 'Enter a valid due date.'
  }

  return errors
}

export function mapTaskFieldErrors(fieldErrors) {
  const allowedFields = new Set(['title', 'description', 'status', 'priority', 'dueDate'])
  const errors = {}

  for (const error of fieldErrors ?? []) {
    if (
      error
      && allowedFields.has(error.field)
      && typeof error.message === 'string'
      && error.message.length > 0
      && !errors[error.field]
    ) {
      errors[error.field] = error.message
    }
  }

  return errors
}
