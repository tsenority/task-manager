import { useRef, useState } from 'react'
import AuthField from '../components/auth/AuthField.jsx'
import AuthForm from '../components/auth/AuthForm.jsx'
import { validateRegistration } from '../components/auth/authValidation.js'
import '../components/auth/AuthForm.css'

function RegisterPage() {
  const [values, setValues] = useState({
    username: '',
    email: '',
    password: '',
    confirmPassword: '',
  })
  const [errors, setErrors] = useState({})
  const [submitted, setSubmitted] = useState(false)
  const [statusMessage, setStatusMessage] = useState('')
  const inputRefs = useRef({})

  function handleChange(field, value) {
    const nextValues = { ...values, [field]: value }
    setValues(nextValues)
    setStatusMessage('')
    if (submitted) {
      setErrors(validateRegistration(nextValues))
    }
  }

  function handleSubmit(event) {
    event.preventDefault()
    setSubmitted(true)

    const nextErrors = validateRegistration(values)
    setErrors(nextErrors)

    const firstInvalidField = Object.keys(nextErrors)[0]
    if (firstInvalidField) {
      setStatusMessage('')
      inputRefs.current[firstInvalidField]?.focus()
      return
    }

    setStatusMessage(
      'Form validation passed. Authentication integration is not yet enabled.',
    )
  }

  return (
    <AuthForm
      description="Create an account to get started."
      linkText={{ text: 'Already have an account?', label: 'Log in' }}
      linkTo="/login"
      onSubmit={handleSubmit}
      statusMessage={statusMessage}
      submitLabel="Create account"
      title="Register"
    >
      <AuthField
        autoComplete="username"
        error={errors.username}
        id="username"
        inputRef={(element) => { inputRefs.current.username = element }}
        label="Username"
        onChange={(event) => handleChange('username', event.target.value)}
        value={values.username}
      />
      <AuthField
        autoComplete="email"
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
