function StatisticCard({ label, tone, value }) {
  return (
    <article className={`dashboard-stat-card dashboard-stat-${tone}`}>
      <h2>{label}</h2>
      <p>{value}</p>
    </article>
  )
}

export default StatisticCard
