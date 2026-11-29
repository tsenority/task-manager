import { Link, Outlet } from 'react-router-dom'
import NavigationBar from './NavigationBar.jsx'
import './AppLayout.css'

function AppLayout() {
  return (
    <div className="app-shell">
      <header className="app-header">
        <div className="app-header-inner">
          <Link className="brand-link" to="/" aria-label="Task Manager home">
            <span className="brand-mark" aria-hidden="true">T</span>
            <span>Task Manager</span>
          </Link>
          <NavigationBar />
        </div>
      </header>
      <main className="page-container">
        <Outlet />
      </main>
      <footer className="app-footer">Simple by design.</footer>
    </div>
  )
}

export default AppLayout
