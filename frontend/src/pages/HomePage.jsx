import './HomePage.css'

function HomePage() {
  return (
    <section className="welcome-content" aria-labelledby="welcome-title">
      <p className="eyebrow">A clearer day starts here</p>
      <h1 id="welcome-title">Make room for what matters.</h1>
      <p className="welcome-description">
        Welcome to Task Manager. A simple, focused space to help you stay
        organized.
      </p>
    </section>
  )
}

export default HomePage
