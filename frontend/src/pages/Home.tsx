import { Link } from 'react-router-dom'

export function Home() {
  return (
    <div className="page">
      <h1>Home</h1>
      <p>
        Use the header to open <Link to="/about">About</Link> or{' '}
        <Link to="/users">Users</Link>, or log in from any page — you will return here after Google
        sign-in only if you started login from this path.
      </p>
    </div>
  )
}
