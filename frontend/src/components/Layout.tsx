import { Link, Outlet, useLocation } from 'react-router-dom'
import { BACKEND } from '../config'
import { useAuth } from '../auth/AuthContext'
import './Layout.css'

export function Layout() {
  const location = useLocation()
  const { me, loading, logout } = useAuth()

  const returnTo = encodeURIComponent(
    `${location.pathname}${location.search}`,
  )
  const loginHref = `${BACKEND}/oauth/redirect?to=${returnTo}`

  return (
    <div className="layout">
      <header className="header">
        <div className="header__brand">
          <Link to="/">Demo</Link>
        </div>
        <nav className="header__nav">
          <Link to="/about">About</Link>
          <Link to="/users">Users</Link>
        </nav>
        <div className="header__auth">
          {loading ? (
            <span className="header__muted">…</span>
          ) : me?.authenticated ? (
            <>
              <span className="header__email" title={me.email ?? undefined}>
                {me.email ?? me.name ?? 'Signed in'}
              </span>
              <button type="button" className="header__logout" onClick={() => void logout()}>
                Log out
              </button>
            </>
          ) : (
            <a className="header__login" href={loginHref}>
              Log in
            </a>
          )}
        </div>
      </header>
      <main className="main">
        <Outlet />
      </main>
    </div>
  )
}
