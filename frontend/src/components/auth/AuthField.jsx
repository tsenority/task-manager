function AuthField({
  autoComplete,
  disabled = false,
  error,
  id,
  inputRef,
  label,
  onChange,
  type = 'text',
  value,
}) {
  const errorId = `${id}-error`

  return (
    <div className="auth-field">
      <label className="auth-label" htmlFor={id}>
        {label}
      </label>
      <input
        ref={inputRef}
        autoComplete={autoComplete}
        className="auth-input"
        disabled={disabled}
        id={id}
        name={id}
        onChange={onChange}
        required
        type={type}
        value={value}
        aria-describedby={error ? errorId : undefined}
        aria-invalid={error ? 'true' : undefined}
      />
      {error && (
        <p className="auth-field-error" id={errorId}>
          {error}
        </p>
      )}
    </div>
  )
}

export default AuthField
