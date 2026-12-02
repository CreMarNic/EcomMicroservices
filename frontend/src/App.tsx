import { useEffect, useState } from 'react'
import { BrowserRouter, Routes, Route } from 'react-router-dom'
import {
  clearAuth,
  getAuthenticatedUser,
  getApiErrorStatus,
  getStoredUser,
  hasStoredAuth,
  type AuthenticatedUser,
} from './api/ecommerceApi'
import { HomePage } from './components/HomePage'
import { CheckoutPage } from './components/CheckoutPage'
import { OrdersPage } from './components/OrdersPage'
import { SignInPage } from './components/SignInPage'

function App() {
  const [authenticated, setAuthenticated] = useState(hasStoredAuth())
  const [user, setUser] = useState<AuthenticatedUser | null>(getStoredUser())
  const [checkingLogin, setCheckingLogin] = useState(hasStoredAuth())
  const [connectionError, setConnectionError] = useState(false)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    if (!hasStoredAuth()) {
      setCheckingLogin(false)
      return
    }

    getAuthenticatedUser()
        .then((authenticatedUser) => {
          setUser(authenticatedUser)
          setAuthenticated(true)
        })
        .catch((error) => {
          if (getApiErrorStatus(error) === 401 || getApiErrorStatus(error) === 403) {
            clearAuth()
            setUser(null)
            setAuthenticated(false)
          } else {
            setConnectionError(true)
          }
        })
        .finally(() => {
          setCheckingLogin(false)
        })
  }, [attempt])

  function handleAuthenticated(authenticatedUser: AuthenticatedUser) {
    setUser(authenticatedUser)
    setAuthenticated(true)
  }

  function handleLogout() {
    clearAuth()
    setUser(null)
    setAuthenticated(false)
  }

  if (checkingLogin) {
    return <p role="status">Connecting to the demo. The services may take a minute to start…</p>
  }

  if (connectionError) {
    return <main className="sign-in-page"><div className="sign-in-form" role="alert">
      <p>The demo is taking longer to wake up. Your session has been kept.</p>
      <button onClick={() => { setConnectionError(false); setCheckingLogin(true); setAttempt(attempt + 1) }}>Try again</button>
    </div></main>
  }

  if (!authenticated) {
    return <SignInPage onAuthenticated={handleAuthenticated} />
  }

  return (
      <BrowserRouter>
        <Routes>
            <Route path="/" element={<HomePage user={user} onLogout={handleLogout} />} />
            <Route path="/checkout" element={<CheckoutPage user={user} onLogout={handleLogout} />} />
            <Route path="/orders" element={<OrdersPage user={user} onLogout={handleLogout} />} />
        </Routes>
      </BrowserRouter>
  )
}

export default App
