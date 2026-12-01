import { useEffect, useRef, useState } from 'react'
import { getTaskErrorMessage } from '../../services/taskErrors.js'
import {
  mapTaskFieldErrors,
  TASK_PRIORITY_OPTIONS,
  TASK_STATUS_OPTIONS,
  validateTask,
} from './taskValidation.js'

function TaskForm({ isBusy, onCancel, onSubmit, task }) {
  const [values, setValues] = useState(() => ({
    title: task?.title ?? '',
    description: task?.description ?? '',
    status: task?.status ?? 'TODO',
    priority: task?.priority ?? 'MEDIUM',
    dueDate: task?.dueDate ?? '',
  }))
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState('')
  const submissionInFlight = useRef(false)
  const isMountedRef = useRef(false)
  const inputRefs = useRef({})
  const isEditing = Boolean(task)
  const isDisabled = isBusy || submissionInFlight.current

  useEffect(() => {
    isMountedRef.current = true
    return () => {
      isMountedRef.current = false
    }
  }, [])

  function handleChange(field, value) {
    setValues((current) => ({ ...current, [field]: value }))
    setErrors((current) => {
      const nextErrors = { ...current }
      delete nextErrors[field]
      return nextErrors
    })
    setFormError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (submissionInFlight.current || isBusy) {
      return
    }

    const nextErrors = validateTask(values)
    setErrors(nextErrors)
    setFormError('')

    const firstInvalidField = Object.keys(nextErrors)[0]
    if (firstInvalidField) {
      inputRefs.current[firstInvalidField]?.focus()
      return
    }

    submissionInFlight.current = true
    try {
      await onSubmit(values)
    } catch (error) {
      if (isMountedRef.current) {
        setErrors(mapTaskFieldErrors(error?.fieldErrors))
        setFormError(getTaskErrorMessage(error))
      }
    } finally {
      submissionInFlight.current = false
    }
  }

  return (
    <section className="task-form-panel" aria-labelledby="task-form-title">
      <h2 id="task-form-title">{isEditing ? 'Edit task' : 'Create task'}</h2>
      <form className="task-form" noValidate onSubmit={handleSubmit}>
        <div className="task-form-field">
          <label htmlFor="task-title">Title</label>
          <input
            ref={(element) => { inputRefs.current.title = element }}
            autoComplete="off"
            disabled={isDisabled}
            id="task-title"
            maxLength={100}
            onChange={(event) => handleChange('title', event.target.value)}
            required
            value={values.title}
            aria-describedby={errors.title ? 'task-title-error' : undefined}
            aria-invalid={errors.title ? 'true' : undefined}
          />
          {errors.title && (
            <p className="task-field-error" id="task-title-error">{errors.title}</p>
          )}
        </div>

        <div className="task-form-field">
          <label htmlFor="task-description">Description</label>
          <textarea
            ref={(element) => { inputRefs.current.description = element }}
            disabled={isDisabled}
            id="task-description"
            maxLength={500}
            onChange={(event) => handleChange('description', event.target.value)}
            rows={4}
            value={values.description}
            aria-describedby={errors.description ? 'task-description-error' : undefined}
            aria-invalid={errors.description ? 'true' : undefined}
          />
          {errors.description && (
            <p className="task-field-error" id="task-description-error">
              {errors.description}
            </p>
          )}
        </div>

        <div className="task-form-row">
          <div className="task-form-field">
            <label htmlFor="task-status">Status</label>
            <select
              ref={(element) => { inputRefs.current.status = element }}
              disabled={isDisabled}
              id="task-status"
              onChange={(event) => handleChange('status', event.target.value)}
              value={values.status}
              aria-describedby={errors.status ? 'task-status-error' : undefined}
              aria-invalid={errors.status ? 'true' : undefined}
            >
              {TASK_STATUS_OPTIONS.map(({ value, label }) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
            {errors.status && (
              <p className="task-field-error" id="task-status-error">{errors.status}</p>
            )}
          </div>

          <div className="task-form-field">
            <label htmlFor="task-priority">Priority</label>
            <select
              ref={(element) => { inputRefs.current.priority = element }}
              disabled={isDisabled}
              id="task-priority"
              onChange={(event) => handleChange('priority', event.target.value)}
              value={values.priority}
              aria-describedby={errors.priority ? 'task-priority-error' : undefined}
              aria-invalid={errors.priority ? 'true' : undefined}
            >
              {TASK_PRIORITY_OPTIONS.map(({ value, label }) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
            {errors.priority && (
              <p className="task-field-error" id="task-priority-error">
                {errors.priority}
              </p>
            )}
          </div>
        </div>

        <div className="task-form-field">
          <label htmlFor="task-due-date">Due date</label>
          <input
            ref={(element) => { inputRefs.current.dueDate = element }}
            disabled={isDisabled}
            id="task-due-date"
            onChange={(event) => handleChange('dueDate', event.target.value)}
            type="date"
            value={values.dueDate}
            aria-describedby={errors.dueDate ? 'task-due-date-error' : undefined}
            aria-invalid={errors.dueDate ? 'true' : undefined}
          />
          {errors.dueDate && (
            <p className="task-field-error" id="task-due-date-error">{errors.dueDate}</p>
          )}
        </div>

        {formError && (
          <p className="task-form-error" role="alert" aria-live="assertive">
            {formError}
          </p>
        )}

        <div className="task-form-actions">
          <button className="task-button task-button-primary" disabled={isDisabled} type="submit">
            {isDisabled ? 'Saving…' : isEditing ? 'Save changes' : 'Create task'}
          </button>
          <button
            className="task-button task-button-secondary"
            disabled={isDisabled}
            onClick={onCancel}
            type="button"
          >
            Cancel
          </button>
        </div>
      </form>
    </section>
  )
}

export default TaskForm
