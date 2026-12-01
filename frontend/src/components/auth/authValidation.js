const MAX_PASSWORD_UTF8_BYTES = 72

function validateUsername(username, { minLength, maxLength } = {}) {
  const normalizedUsername = username.trim()

  if (!normalizedUsername) {
    return 'Username is required.'
  }
  if (minLength && normalizedUsername.length < minLength) {
    return `Username must be at least ${minLength} characters.`
  }
  if (maxLength && normalizedUsername.length > maxLength) {
    return `Username must be no more than ${maxLength} characters.`
  }
  return ''
}

function validateEmail(email) {
  const normalizedEmail = email.trim()

  if (!normalizedEmail) {
    return 'Email is required.'
  }
  if (normalizedEmail.length > 254) {
    return 'Email must be no more than 254 characters.'
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/u.test(normalizedEmail)) {
    return 'Enter a valid email address.'
  }
  return ''
}

function validatePassword(password, minCodePoints) {
  if (!password.trim()) {
    return 'Password is required.'
  }
  if ([...password].length < minCodePoints) {
    return `Password must contain at least ${minCodePoints} character${minCodePoints === 1 ? '' : 's'}.`
  }
  if (new TextEncoder().encode(password).length > MAX_PASSWORD_UTF8_BYTES) {
    return 'Password must be no more than 72 UTF-8 bytes.'
  }
  return ''
}

export function validateLogin(values) {
  const errors = {
    username: validateUsername(values.username),
    password: validatePassword(values.password, 1),
  }

  return Object.fromEntries(
    Object.entries(errors).filter(([, error]) => error),
  )
}

export function validateRegistration(values) {
  const errors = {
    username: validateUsername(values.username, { minLength: 3, maxLength: 50 }),
    email: validateEmail(values.email),
    password: validatePassword(values.password, 8),
    confirmPassword: !values.confirmPassword
      ? 'Please confirm your password.'
      : values.confirmPassword !== values.password
        ? 'Passwords do not match.'
        : '',
  }

  return Object.fromEntries(
    Object.entries(errors).filter(([, error]) => error),
  )
}

export function mapBackendFieldErrors(fieldErrors, allowedFields) {
  const allowed = new Set(allowedFields)
  const errors = {}

  for (const error of fieldErrors ?? []) {
    if (
      allowed.has(error.field)
      && typeof error.message === 'string'
      && error.message.length > 0
      && !errors[error.field]
    ) {
      errors[error.field] = error.message
    }
  }

  return errors
}
