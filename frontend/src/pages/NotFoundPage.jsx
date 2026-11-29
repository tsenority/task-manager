import { Link } from 'react-router-dom'
import './NotFoundPage.css'

function NotFoundPage() {
  return (
    <section className="not-found-page" aria-labelledby="page-title">
      <p className="eyebrow">404 · Page not found</p>
      <h1 id="page-title">This page isn’t here.</h1>
      <p className="not-found-description">
        The address may be incorrect, or the page may have moved.
      </p>
      <Link className="home-link" to="/">Return to Home</Link>
    </section>
  )
}

export default NotFoundPage
