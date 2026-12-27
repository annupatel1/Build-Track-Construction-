export const THEMES = ['teal', 'terracotta']
export const DEFAULT_THEME = 'terracotta'
export const THEME_STORAGE_KEY = 'cm_theme'

export const THEME_META = {
  terracotta: { themeColor: '#b84718', favicon: '/favicon-terracotta.svg' },
  teal: { themeColor: '#138680', favicon: '/favicon.svg' },
}

export function normalizeTheme(value) {
  if (typeof value !== 'string') return null
  const theme = value.trim().toLowerCase()
  return THEMES.includes(theme) ? theme : null
}

export function resolveTheme({ search = '', stored = null, buildDefault = DEFAULT_THEME } = {}) {
  let param = null
  try {
    param = new URLSearchParams(search).get('theme')
  } catch {
    // Ignore malformed query strings and fall through to other sources.
  }
  return (
    normalizeTheme(param) ||
    normalizeTheme(stored) ||
    normalizeTheme(buildDefault) ||
    DEFAULT_THEME
  )
}

function readStoredTheme() {
  try {
    return window.localStorage.getItem(THEME_STORAGE_KEY)
  } catch {
    return null
  }
}

export function applyTheme(theme, { persist = false } = {}) {
  const resolved = normalizeTheme(theme) || DEFAULT_THEME
  document.documentElement.setAttribute('data-theme', resolved)

  const meta = THEME_META[resolved]
  const themeColor = document.querySelector('meta[name="theme-color"]')
  if (themeColor) themeColor.setAttribute('content', meta.themeColor)
  const icon = document.querySelector('link[rel="icon"]')
  if (icon) icon.setAttribute('href', meta.favicon)

  if (persist) {
    try {
      window.localStorage.setItem(THEME_STORAGE_KEY, resolved)
    } catch {
      // Storage can be unavailable in private mode; the theme still applies.
    }
  }
  return resolved
}

export function initTheme(buildDefault = DEFAULT_THEME) {
  if (typeof window === 'undefined' || typeof document === 'undefined') return DEFAULT_THEME
  return applyTheme(resolveTheme({
    search: window.location.search,
    stored: readStoredTheme(),
    buildDefault,
  }))
}
