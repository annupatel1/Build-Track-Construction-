import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const css = readFileSync(new URL('../index.css', import.meta.url), 'utf8')

function readBlock(selectorPattern) {
  const block = css.match(new RegExp(`${selectorPattern}\\s*\\{([\\s\\S]*?)\\}`))
  assert.ok(block, `Missing CSS block matching ${selectorPattern}`)
  const tokens = {}
  for (const [, name, value] of block[1].matchAll(/--color-([a-z0-9-]+):\s*(#[0-9a-fA-F]{6})\s*;/g)) {
    tokens[name] = value.toLowerCase()
  }
  return tokens
}

const terracotta = readBlock('@theme')
const teal = readBlock(':root\\[data-theme="teal"\\]')

function luminance(hex) {
  const channels = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255)
  const [r, g, b] = channels.map((c) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4))
  return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

function contrast(a, b) {
  const [lighter, darker] = [luminance(a), luminance(b)].sort((x, y) => y - x)
  return (lighter + 0.05) / (darker + 0.05)
}

const white = '#ffffff'
const required = [
  ...Array.from({ length: 10 }, (_, i) => `ink-${i * 100 === 0 ? 50 : i * 100}`),
  ...Array.from({ length: 10 }, (_, i) => `brand-${i * 100 === 0 ? 50 : i * 100}`),
  'field',
]

test('terracotta theme defines the complete palette and secondary tokens', () => {
  for (const token of required) assert.ok(terracotta[token], `Missing terracotta --color-${token}`)
  assert.equal(terracotta['brand-600'], '#b84718')
  assert.equal(terracotta['brand-400'], '#e76f2e')
  assert.equal(terracotta['brand-300'], '#ffa366')
})

test('terracotta theme keeps text and controls accessible', () => {
  const checks = [
    ['text on ivory', 'ink-900', 'ink-50', 7],
    ['body text', 'ink-800', 'ink-50', 7],
    ['secondary text', 'ink-600', 'ink-50', 4.5],
    ['muted text', 'ink-500', 'ink-50', 4.5],
    ['muted icons/placeholders on light', 'ink-400', 'ink-50', 3],
    ['muted text on dark', 'ink-400', 'ink-900', 4.5],
    ['light text on dark', 'ink-300', 'ink-900', 4.5],
    ['light text on dark surfaces', 'ink-200', 'ink-900', 4.5],
    ['primary link', 'brand-600', 'ink-50', 4.5],
    ['primary link on cream', 'brand-600', 'brand-50', 4.5],
    ['hover link', 'brand-700', 'ink-50', 4.5],
    ['badge text', 'brand-800', 'brand-50', 4.5],
    ['accent on dark', 'brand-300', 'ink-900', 4.5],
  ]
  for (const [label, fg, bg, min] of checks) {
    const ratio = contrast(terracotta[fg], terracotta[bg])
    assert.ok(ratio >= min, `${label}: ${fg}/${bg} is ${ratio.toFixed(2)}:1, need ${min}:1`)
  }

  for (const [surface, bg] of [['white', white], ['ivory', terracotta['ink-50']]]) {
    for (const token of ['brand-500', 'brand-600', 'brand-700']) {
      const ratio = contrast(white, terracotta[token])
      assert.ok(ratio >= 4.5, `White on ${token} (${surface}) is ${ratio.toFixed(2)}:1, need 4.5:1`)
    }
    for (const token of ['brand-400', 'brand-500']) {
      const ratio = contrast(terracotta[token], bg)
      assert.ok(ratio >= 3, `${token} on ${surface} is ${ratio.toFixed(2)}:1, need 3:1`)
    }
    const fieldRatio = contrast(terracotta.field, bg)
    assert.ok(fieldRatio >= 3, `field border on ${surface} is ${fieldRatio.toFixed(2)}:1, need 3:1`)
  }
})

test('legacy teal theme is an exact snapshot of the pre-terracotta palette', () => {
  assert.deepEqual(teal, {
    'ink-50': '#f6f7f8',
    'ink-100': '#eceff0',
    'ink-200': '#dce0e2',
    'ink-300': '#b9c0c4',
    'ink-400': '#8d979c',
    'ink-500': '#6a7479',
    'ink-600': '#4f585d',
    'ink-700': '#3a4146',
    'ink-800': '#2a3034',
    'ink-900': '#1e2326',
    'brand-50': '#eaf7f6',
    'brand-100': '#cdeceb',
    'brand-200': '#9fdad7',
    'brand-300': '#6cc3be',
    'brand-400': '#3aa8a2',
    'brand-500': '#1f918b',
    'brand-600': '#138680',
    'brand-700': '#0f6b66',
    'brand-800': '#0d5450',
    'brand-900': '#0b3f3c',
    field: '#dce0e2',
  })
})
