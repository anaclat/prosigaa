import type { ReactNode } from 'react'
import { Routes, Route, Navigate, useNavigate } from 'react-router-dom'
import { useEffect } from 'react'
import { AppProvider } from './context/AppContext'
import { LandingPage } from './pages/LandingPage'
import { FeedPage } from './pages/FeedPage'
import { CommentsPage } from './pages/CommentsPage'
import { AuthPage } from './pages/AuthPage'

function hasSession(): boolean {
  const userId = Number(window.localStorage.getItem('usuarioId'))
  return Number.isSafeInteger(userId) && userId > 0 && Boolean(window.localStorage.getItem('accessToken'))
}

function OAuthCallback() {
  const navigate = useNavigate()

  useEffect(() => {
    const query = new URLSearchParams(window.location.search)
    const fragment = new URLSearchParams(window.location.hash.slice(1))
    const error = query.get('error')
    const token = fragment.get('token')
    const userId = query.get('usuarioId')
    const userName = query.get('usuarioNome')
    if (!error && token && userId) {
      window.localStorage.setItem('accessToken', token)
      window.localStorage.setItem('usuarioId', userId)
      if (userName) window.localStorage.setItem('usuarioNome', userName)
      window.history.replaceState(null, '', window.location.pathname)
      navigate('/feed', { replace: true })
      return
    }
    const reason = error ? encodeURIComponent(error) : 'erro'
    navigate(`/login?google=${reason}`, { replace: true })
  }, [navigate])

  return <main className="auth-layout"><p>Concluindo seu login com Google...</p></main>
}

function RequireAuth({ children }: { children: ReactNode }) {
  return hasSession()
    ? children
    : <Navigate to="/" replace />
}

function App() {
  return (
    <AppProvider>
      <Routes>
        <Route path="/oauth2/callback" element={<OAuthCallback />} />
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={hasSession() ? <Navigate to="/feed" replace /> : <AuthPage />} />
        <Route path="/feed" element={<RequireAuth><FeedPage /></RequireAuth>} />
        <Route path="/curtidas" element={<RequireAuth><FeedPage /></RequireAuth>} />
        <Route path="/comentarios/:postId" element={<RequireAuth><CommentsPage /></RequireAuth>} />
        <Route path="/cadastro" element={hasSession() ? <Navigate to="/feed" replace /> : <AuthPage initialMode="register" />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </AppProvider>
  )
}

export default App
