import { useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import AuthField from '../components/auth/AuthField.jsx'
import AuthForm from '../components/auth/AuthForm.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { getAuthErrorMessage } from '../services/authErrors.js'
import { mapBackendFieldErrors, validateLogin } from '../components/auth/authValidation.js'
import '../components/auth/AuthForm.css'

function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [values, setValues] = useState({ username: '', password: '' })
  const [errors, setErrors] = useState({})
  const [submitted, setSubmitted] = useState(false)
  const [statusMessage, setStatusMessage] = useState(
    location.state?.registrationComplete
      ? 'Your account was created. You can now log in.'
      : '',
  )
  const [statusType, setStatusType] = useState('status')
  const [isSubmitting, setIsSubmitting] = useState(false)
  const submissionInFlight = useRef(false)
  const inputRefs = useRef({})

  function handleChange(field, value) {
    const nextValues = { ...values, [field]: value }
    setValues(nextValues)
    setStatusMessage('')
    setStatusType('status')
    if (submitted) {
      setErrors(validateLogin(nextValues))
    }
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submissionInFlight.current) {
      return
    }
    setSubmitted(true)

    const nextErrors = validateLogin(values)
    setErrors(nextErrors)

    const firstInvalidField = Object.keys(nextErrors)[0]
    if (firstInvalidField) {
      setStatusMessage('')
      inputRefs.current[firstInvalidField]?.focus()
      return
    }

    submissionInFlight.current = true
    setIsSubmitting(true)
    let authenticated = false
    try {
      await login({ username: values.username, password: values.password })
      setValues((current) => ({ ...current, password: '' }))
      authenticated = true
    } catch (error) {
      setErrors(mapBackendFieldErrors(error?.fieldErrors, ['username', 'password']))
      setStatusMessage(getAuthErrorMessage(error, 'login'))
      setStatusType('error')
    } finally {
      submissionInFlight.current = false
      setIsSubmitting(false)
      if (authenticated) {
        navigate('/dashboard', { replace: true })
      }
    }
  }

  return (
    <AuthForm
      description="Enter your username and password to continue."
      linkText={{ text: "Don't have an account?", label: 'Register' }}
      linkTo="/register"
      isSubmitting={isSubmitting}
      onSubmit={handleSubmit}
      statusMessage={statusMessage}
      statusType={statusType}
      submitLabel="Log in"
      title="Login"
    >
      <AuthField
        autoComplete="username"
        disabled={isSubmitting}
        error={errors.username}
        id="username"
        inputRef={(element) => { inputRefs.current.username = element }}
        label="Username"
        onChange={(event) => handleChange('username', event.target.value)}
        value={values.username}
      />
      <AuthField
        autoComplete="current-password"
        disabled={isSubmitting}
        error={errors.password}
        id="password"
        inputRef={(element) => { inputRefs.current.password = element }}
        label="Password"
        onChange={(event) => handleChange('password', event.target.value)}
        type="password"
        value={values.password}
      />
    </AuthForm>
  )
}

export default LoginPage
