import React, { useEffect, useMemo, useState } from 'react'
import { ExternalLink, ShieldCheck, ShoppingBag, Smartphone, UserRound } from 'lucide-react'

/**
 * Landing page for links shared from the Android app:
 *   /listing/<listingId>   /seller/<uidOrName>   /market
 *
 * When Android App Links are verified (assetlinks.json deployed) the OS opens these URLs
 * straight in the app and this page never shows. Otherwise it hands the link back to the
 * installed app through the `holdhightheshop://` scheme (Chrome `intent://` on Android),
 * so a shared link never dead-ends in the browser.
 */

const ANDROID_PACKAGE = 'com.nevergrowold.holdhightheshop'
const APP_SCHEME = 'holdhightheshop'

/** Only plain ids/names: never let a crafted path inject extra URL parts into the deep link. */
function cleanSegment(raw) {
  if (!raw) return ''
  let decoded = raw
  try {
    decoded = decodeURIComponent(raw)
  } catch {
    // keep raw
  }
  return decoded.replace(/[^\p{L}\p{N} _.'-]/gu, '').trim().slice(0, 80)
}

export function parseShareRoute(pathname) {
  const segments = pathname.split('/').filter(Boolean)
  const section = (segments[0] || '').toLowerCase()
  const arg = cleanSegment(segments[1])
  if (section === 'listing' && arg) return { kind: 'listing', arg }
  if (section === 'seller' && arg) return { kind: 'seller', arg }
  if (section === 'market') return { kind: 'market', arg: '' }
  return null
}

export function isShareRoute(pathname) {
  return parseShareRoute(pathname) !== null
}

function buildLinks(route) {
  const host = route.kind
  const path = route.arg ? `/${encodeURIComponent(route.arg)}` : ''
  const schemeUrl = `${APP_SCHEME}://${host}${path}`
  const intentUrl =
    `intent://${host}${path}#Intent;scheme=${APP_SCHEME};package=${ANDROID_PACKAGE};` +
    `S.browser_fallback_url=${encodeURIComponent(window.location.href.split('#')[0] + '#no-app')};end`
  return { schemeUrl, intentUrl }
}

const COPY = {
  listing: {
    icon: ShoppingBag,
    kicker: 'Shared listing',
    title: 'Open this listing in Hold High The Shop',
    body: 'A UC student shared a Campus Market listing with you. Listings are only visible to verified UC students inside the app.',
  },
  seller: {
    icon: UserRound,
    kicker: 'Shared profile',
    title: 'View this student in Hold High The Shop',
    body: 'A UC student shared a seller profile with you. Profiles are only visible to verified UC students inside the app.',
  },
  market: {
    icon: ShoppingBag,
    kicker: 'Campus Market',
    title: 'Buy, sell, lend and swap with verified UC students',
    body: 'Open Hold High The Shop to browse the Campus Market.',
  },
}

export default function ShareLinkPage() {
  const route = useMemo(() => parseShareRoute(window.location.pathname), [])
  const isAndroid = /Android/i.test(navigator.userAgent)
  const [noApp, setNoApp] = useState(() => window.location.hash === '#no-app')

  // An unparseable id still gets a working button, pointed at the market.
  const links = useMemo(() => buildLinks(route || { kind: 'market', arg: '' }), [route])
  const openHref = isAndroid ? links.intentUrl : links.schemeUrl

  useEffect(() => {
    document.title = 'Hold High The Shop'
    // Try handing the link to the installed app right away on Android phones.
    if (!links || !isAndroid || noApp) return undefined
    const timer = window.setTimeout(() => {
      window.location.href = links.intentUrl
    }, 250)
    return () => window.clearTimeout(timer)
  }, [links, isAndroid, noApp])

  useEffect(() => {
    const onHash = () => setNoApp(window.location.hash === '#no-app')
    window.addEventListener('hashchange', onHash)
    return () => window.removeEventListener('hashchange', onHash)
  }, [])

  // main.jsx routes here on path shape alone, but cleanSegment can strip an id
  // down to nothing (e.g. /listing/%2F). Returning null rendered a blank white
  // page; send those visitors somewhere useful instead.
  const copy = COPY[route?.kind] || COPY.market
  const Icon = copy.icon

  return (
    <div className="min-h-screen bg-[#F5F3EA] flex flex-col items-center justify-center px-4 py-10 relative overflow-hidden">
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -top-28 -right-24 w-80 h-80 rounded-full bg-[#C7DED3]/40 blur-3xl"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -bottom-28 -left-24 w-80 h-80 rounded-full bg-[#C7DED3]/35 blur-3xl"
      />

      <div className="w-full max-w-md relative z-10">
        <div className="flex flex-col items-center mb-6 text-center">
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-[#E4EFEA] border border-[#C7DED3] text-[#07683B] text-[11px] font-semibold tracking-wider uppercase">
            <ShieldCheck className="w-3.5 h-3.5" />
            University of the Cordilleras · Baguio
          </div>
          <h1 className="mt-3 text-xl font-bold text-[#131A15] tracking-tight font-display">
            Hold High The Shop
          </h1>
          <p className="text-xs text-[#606D64] mt-0.5">Campus Marketplace · Verified Student Access</p>
        </div>

        <div className="bg-white rounded-3xl border border-[#E3DECB] shadow-sm overflow-hidden">
          <div className="h-1.5 w-full bg-gradient-to-r from-[#07683B] via-[#0E8A50] to-[#05512E]" />
          <div className="p-7 sm:p-8 flex flex-col items-center text-center">
            <div className="w-16 h-16 rounded-full bg-[#E4EFEA] flex items-center justify-center">
              <Icon className="w-8 h-8 text-[#07683B]" />
            </div>
            <span className="mt-4 text-[11px] font-semibold uppercase tracking-widest text-[#07683B]">
              {copy.kicker}
            </span>
            <h2 className="mt-1.5 text-xl font-bold text-[#131A15] font-display">{copy.title}</h2>
            <p className="mt-2.5 text-sm text-[#37433B] leading-relaxed">{copy.body}</p>

            <a
              href={openHref}
              className="mt-6 w-full h-12 rounded-2xl bg-[#07683B] hover:bg-[#05512E] active:scale-[0.99] transition text-white text-sm font-semibold flex items-center justify-center gap-2 shadow-sm"
            >
              <Smartphone className="w-4 h-4" />
              Open in Hold High The Shop
            </a>

            {noApp ? (
              <p className="mt-4 text-xs text-[#B45309] leading-relaxed">
                Hold High The Shop doesn&apos;t seem to be installed on this phone. Ask your
                classmate for the app, sign in with your UC student email, then open this link
                again.
              </p>
            ) : (
              <p className="mt-4 text-xs text-[#606D64] leading-relaxed">
                {isAndroid
                  ? 'Nothing happened? Tap the button above to open the app.'
                  : 'Hold High The Shop is an Android app. Open this link on your Android phone.'}
              </p>
            )}

            <p className="mt-5 inline-flex items-center gap-1.5 text-[11px] text-[#606D64] break-all">
              <ExternalLink className="w-3 h-3 shrink-0" />
              {window.location.host}
              {window.location.pathname}
            </p>
          </div>
        </div>
      </div>
    </div>
  )
}
