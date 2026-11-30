import { useRef, useState } from 'react'
import AuthField from '../components/auth/AuthField.jsx'
import AuthForm from '../components/auth/AuthForm.jsx'
import { validateLogin } from '../components/auth/authValidation.js'
import '../components/auth/AuthForm.css'

function LoginPage() {
  const [values, setValues] = useState({ username: '', password: '' })
  const [errors, setErrors] = useState({})
  const [submitted, setSubmitted] = useState(false)
  const [statusMessage, setStatusMessage] = useState('')
  const inputRefs = useRef({})

  function handleChange(field, value) {
    const nextValues = { ...values, [field]: value }
    setValues(nextValues)
    setStatusMessage('')
    if (submitted) {
      setErrors(validateLogin(nextValues))
    }
  }

  function handleSubmit(event) {
    event.preventDefault()
    setSubmitted(true)

    const nextErrors = validateLogin(values)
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
      description="Enter your username and password to continue."
      linkText={{ text: "Don't have an account?", label: 'Register' }}
      linkTo="/register"
      onSubmit={handleSubmit}
      statusMessage={statusMessage}
      submitLabel="Log in"
      title="Login"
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
        autoComplete="current-password"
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
