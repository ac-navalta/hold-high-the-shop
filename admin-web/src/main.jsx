import React, { Suspense, lazy } from 'react'
import ReactDOM from 'react-dom/client'
import './index.css'

const AdminApp = lazy(() => import('./App.jsx'))
const AuthActionPage = lazy(() => import('./AuthActionPage.jsx'))
const ShareLinkPage = lazy(() => import('./ShareLinkPage.jsx'))

const pathname = window.location.pathname.replace(/\/+$/, '') || '/'
const searchParams = new URLSearchParams(window.location.search)
const hasAuthActionParams = Boolean(
  searchParams.get('mode') && (searchParams.get('token') || searchParams.get('oobCode'))
)
const isAuthActionRoute = pathname === '/auth/action' || hasAuthActionParams
// Links shared from the Android app: /listing/<id>, /seller/<uid>, /market
const isShareRoute = !isAuthActionRoute && /^\/(listing|seller)\/[^/]+$|^\/market(\/.*)?$/i.test(pathname)

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <Suspense
      fallback={
        <div className="min-h-screen bg-[#F5F3EA] flex items-center justify-center text-sm font-medium text-[#07683B]">
          Loading Hold High The Shop…
        </div>
      }
    >
      {isAuthActionRoute ? <AuthActionPage /> : isShareRoute ? <ShareLinkPage /> : <AdminApp />}
    </Suspense>
  </React.StrictMode>
)
