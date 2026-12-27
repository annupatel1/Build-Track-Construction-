import test from 'node:test'
import assert from 'node:assert/strict'
import { DEFAULT_THEME, THEMES, normalizeTheme, resolveTheme } from './theme.js'

test('normalizeTheme accepts known themes and rejects everything else', () => {
  assert.equal(normalizeTheme('teal'), 'teal')
  assert.equal(normalizeTheme('  Terracotta '), 'terracotta')
  assert.equal(normalizeTheme('blue'), null)
  assert.equal(normalizeTheme(''), null)
  assert.equal(normalizeTheme(undefined), null)
  assert.equal(DEFAULT_THEME, 'terracotta')
  assert.deepEqual(THEMES, ['teal', 'terracotta'])
})

test('resolveTheme prefers a valid ?theme= override without persisting it', () => {
  assert.equal(resolveTheme({ search: '?theme=teal', stored: 'terracotta', buildDefault: 'terracotta' }), 'teal')
  assert.equal(resolveTheme({ search: '?theme=terracotta', stored: 'teal' }), 'terracotta')
})

test('resolveTheme ignores invalid query values and falls back to storage then env', () => {
  assert.equal(resolveTheme({ search: '?theme=purple', stored: 'teal', buildDefault: 'terracotta' }), 'teal')
  assert.equal(resolveTheme({ search: '', stored: 'purple', buildDefault: 'teal' }), 'teal')
  assert.equal(resolveTheme({ search: '', stored: null, buildDefault: 'nope' }), 'terracotta')
})
