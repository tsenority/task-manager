import { NavLink } from 'react-router-dom'
import './NavigationBar.css'

const navigationItems = [
  { label: 'Home', to: '/', end: true },
  { label: 'Dashboard', to: '/dashboard', end: true },
  { label: 'Tasks', to: '/tasks', end: true },
  { label: 'Login', to: '/login', end: true },
  { label: 'Register', to: '/register', end: true },
]

function NavigationBar() {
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
      </ul>
    </nav>
  )
}

export default NavigationBar
