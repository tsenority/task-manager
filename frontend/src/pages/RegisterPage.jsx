import { useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import AuthField from '../components/auth/AuthField.jsx'
import AuthForm from '../components/auth/AuthForm.jsx'
import { useAuth } from '../context/AuthContext.jsx'
import { getAuthErrorMessage } from '../services/authErrors.js'
import { mapBackendFieldErrors, validateRegistration } from '../components/auth/authValidation.js'
import '../components/auth/AuthForm.css'

function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [values, setValues] = useState({
    username: '',
    email: '',
    password: '',
    confirmPassword: '',
  })
  const [errors, setErrors] = useState({})
  const [submitted, setSubmitted] = useState(false)
  const [statusMessage, setStatusMessage] = useState('')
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
      setErrors(validateRegistration(nextValues))
    }
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submissionInFlight.current) {
      return
    }
    setSubmitted(true)

    const nextErrors = validateRegistration(values)
    setErrors(nextErrors)

    const firstInvalidField = Object.keys(nextErrors)[0]
    if (firstInvalidField) {
      setStatusMessage('')
      inputRefs.current[firstInvalidField]?.focus()
      return
    }

    submissionInFlight.current = true
    setIsSubmitting(true)
    let registered = false
    try {
      await register(values)
      setValues({
        username: '',
        email: '',
        password: '',
        confirmPassword: '',
      })
      registered = true
    } catch (error) {
      setErrors(mapBackendFieldErrors(
        error?.fieldErrors,
        ['username', 'email', 'password'],
      ))
      setStatusMessage(getAuthErrorMessage(error, 'register'))
      setStatusType('error')
    } finally {
      submissionInFlight.current = false
      setIsSubmitting(false)
      if (registered) {
        navigate('/login', {
          replace: true,
          state: { registrationComplete: true },
        })
      }
    }
  }

  return (
    <AuthForm
      description="Create an account to get started."
      linkText={{ text: 'Already have an account?', label: 'Log in' }}
      linkTo="/login"
      isSubmitting={isSubmitting}
      onSubmit={handleSubmit}
      statusMessage={statusMessage}
      statusType={statusType}
      submitLabel="Create account"
      title="Register"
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
        autoComplete="email"
        disabled={isSubmitting}
        error={errors.email}
        id="email"
        inputRef={(element) => { inputRefs.current.email = element }}
        label="Email"
        onChange={(event) => handleChange('email', event.target.value)}
        type="email"
        value={values.email}
      />
      <AuthField
        autoComplete="new-password"
        disabled={isSubmitting}
        error={errors.password}
        id="password"
        inputRef={(element) => { inputRefs.current.password = element }}
        label="Password"
        onChange={(event) => handleChange('password', event.target.value)}
        type="password"
        value={values.password}
      />
      <AuthField
        autoComplete="new-password"
        disabled={isSubmitting}
        error={errors.confirmPassword}
        id="confirmPassword"
        inputRef={(element) => { inputRefs.current.confirmPassword = element }}
        label="Confirm password"
        onChange={(event) => handleChange('confirmPassword', event.target.value)}
        type="password"
        value={values.confirmPassword}
      />
    </AuthForm>
  )
}

export default RegisterPage
