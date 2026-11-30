import { Link } from 'react-router-dom'

function AuthForm({
  children,
  description,
  linkText,
  linkTo,
  onSubmit,
  statusMessage,
  submitLabel,
  title,
}) {
  return (
    <section className="auth-page" aria-labelledby="auth-title">
      <form className="auth-card" noValidate onSubmit={onSubmit}>
        <p className="auth-eyebrow">Task Manager</p>
        <h1 id="auth-title">{title}</h1>
        <p className="auth-description">{description}</p>
        <div className="auth-fields">{children}</div>
        <button className="auth-submit" type="submit">
          {submitLabel}
        </button>
        {statusMessage && (
          <p className="auth-status" role="status" aria-live="polite">
            {statusMessage}
          </p>
        )}
        <p className="auth-switch">
          {linkText.text}{' '}
          <Link to={linkTo}>{linkText.label}</Link>
        </p>
      </form>
    </section>
  )
}

export default AuthForm
