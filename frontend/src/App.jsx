import './App.css'

function App() {
  return (
    <main className="welcome">
      <header className="site-header">
        <span className="brand-mark" aria-hidden="true">T</span>
        <span className="brand-name">Task Manager</span>
      </header>
      <section className="welcome-content" aria-labelledby="welcome-title">
        <p className="eyebrow">A clearer day starts here</p>
        <h1 id="welcome-title">Make room for what matters.</h1>
        <p className="welcome-description">
          Welcome to Task Manager. A simple, focused space to help you stay
          organized.
        </p>
      </section>
      <footer className="site-footer">Simple by design.</footer>
    </main>
  )
}

export default App
