import { NavLink, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import './NavigationBar.css'

function NavigationBar() {
  const { isAuthenticated, logout } = useAuth()
  const navigate = useNavigate()
  const navigationItems = [
    { label: 'Home', to: '/', end: true },
    ...(isAuthenticated
      ? [
          { label: 'Dashboard', to: '/dashboard', end: true },
          { label: 'Tasks', to: '/tasks', end: true },
        ]
      : [
          { label: 'Login', to: '/login', end: true },
          { label: 'Register', to: '/register', end: true },
        ]),
  ]

  function handleLogout() {
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <nav aria-label="Main navigation">
      <ul className="navigation-list">
        {navigationItems.map(({ label, to, end }) => (
          <li key={to}>
            <NavLink
              className={({ isActive }) =>
                isActive ? 'navigation-link active' : 'navigation-link'
              }
              end={end}
              to={to}
            >
              {label}
            </NavLink>
          </li>
        ))}
        {isAuthenticated && (
          <li>
            <button
              className="navigation-link navigation-button"
              onClick={handleLogout}
              type="button"
            >
              Log out
            </button>
          </li>
        )}
      </ul>
    </nav>
  )
}

export default NavigationBar
