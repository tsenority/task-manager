function formatPercentage(value) {
  return new Intl.NumberFormat(undefined, {
    maximumFractionDigits: 2,
  }).format(value)
}

function CompletionProgress({ completionRate }) {
  return (
    <section className="dashboard-panel dashboard-completion" aria-labelledby="completion-title">
      <div className="dashboard-completion-heading">
        <h2 id="completion-title">Overall completion</h2>
        <strong>{formatPercentage(completionRate)}%</strong>
      </div>
      <progress
        aria-label="Overall task completion"
        className="dashboard-progress-bar"
        max="100"
        value={completionRate}
      >
        {formatPercentage(completionRate)}%
      </progress>
      <p>Percentage of your tasks that are completed.</p>
    </section>
  )
}

export default CompletionProgress
