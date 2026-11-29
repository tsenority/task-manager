import './PlaceholderPage.css'

function PlaceholderPage({ title, description }) {
  return (
    <section className="placeholder-page" aria-labelledby="page-title">
      <p className="eyebrow">Coming soon</p>
      <h1 id="page-title">{title}</h1>
      <p className="placeholder-description">{description}</p>
    </section>
  )
}

export default PlaceholderPage
