import { useEffect, useRef, useState } from 'react'
import { MessageSquare, RotateCcw, Send, X } from 'lucide-react'
import api, { errorMessage } from '../lib/api'
import { useT } from '../i18n/LanguageContext'
import WhatsAppButton from './WhatsAppButton'

const EMOJI_RE = /[\p{Extended_Pictographic}\u{FE0F}\u{200D}\u{20E3}]/gu
const withoutEmoji = (value) => String(value ?? '').replace(EMOJI_RE, '')

const STARTERS = {
  en: [
    'Cost to build 2000 sq ft house?',
    'Material needed for 1500 sq ft',
    'How many days to cure concrete?',
    'How to track wages in BuildTrack?',
  ],
  hi: [
    '2000 sq ft घर बनाने में कितना खर्च आएगा?',
    '1500 sq ft के लिए कितना सीमेंट और सरिया लगेगा?',
    'छत की तराई कितने दिन करनी चाहिए?',
    'BuildTrack में मज़दूरी कैसे ट्रैक करें?',
  ],
}

const WELCOME = {
  en: 'Hi! Ask me about construction costs (like "2000 sq ft house cost"), basic material quantities, curing/shuttering rules, or how to use BuildTrack.',
  hi: 'नमस्ते! मुझसे घर बनाने का खर्च (जैसे "2000 sq ft घर का खर्च"), मटेरियल का अनुमान, तराई/शटरिंग नियम, या BuildTrack के बारे में पूछें।',
}

export default function AssistantWidget({ liftForMobileNav = false }) {
  const { lang } = useT()
  const isHi = lang === 'hi'
  const [open, setOpen] = useState(false)
  const [liveAi, setLiveAi] = useState(false)
  const [input, setInput] = useState('')
  const [busy, setBusy] = useState(false)
  const [messages, setMessages] = useState(() => [
    { role: 'assistant', content: isHi ? WELCOME.hi : WELCOME.en, mode: 'WELCOME' },
  ])
  const scrollRef = useRef(null)
  const inputRef = useRef(null)

  useEffect(() => {
    setMessages((prev) => {
      if (prev.length === 1 && prev[0].mode === 'WELCOME') {
        return [{ role: 'assistant', content: isHi ? WELCOME.hi : WELCOME.en, mode: 'WELCOME' }]
      }
      return prev
    })
  }, [isHi])

  useEffect(() => {
    if (!open) return
    let active = true
    api.get('/api/assistant/status')
      .then(({ data }) => { if (active) setLiveAi(Boolean(data?.liveAi)) })
      .catch(() => {})
    const timer = setTimeout(() => inputRef.current?.focus(), 60)
    return () => { active = false; clearTimeout(timer) }
  }, [open])

  useEffect(() => {
    if (scrollRef.current) {
      scrollRef.current.scrollTop = scrollRef.current.scrollHeight
    }
  }, [messages, busy, open])

  const resetChat = () => {
    setMessages([{ role: 'assistant', content: isHi ? WELCOME.hi : WELCOME.en, mode: 'WELCOME' }])
    setInput('')
  }

  const sendMessage = async (textOverride) => {
    const text = (textOverride ?? input).trim()
    if (!text || busy) return

    const history = messages
      .filter((m) => m.mode !== 'WELCOME' && !m.error)
      .slice(-8)
      .map(({ role, content }) => ({ role, content }))

    const nextMessages = [...messages, { role: 'user', content: text }]
    setMessages(nextMessages)
    setInput('')
    setBusy(true)

    try {
      const { data } = await api.post('/api/assistant/chat', {
        message: text,
        history,
        language: isHi ? 'hi' : 'en',
      })
      setMessages([
        ...nextMessages,
        {
          role: 'assistant',
          content: data.reply,
          mode: data.mode,
          note: data.note,
        },
      ])
    } catch (err) {
      setMessages([
        ...nextMessages,
        {
          role: 'assistant',
          content: errorMessage(err, isHi
            ? 'अभी जवाब नहीं मिल सका। कृपया थोड़ी देर बाद दोबारा कोशिश करें।'
            : 'Could not reach the assistant right now. Please try again shortly.'),
          error: true,
        },
      ])
    } finally {
      setBusy(false)
    }
  }

  const onSubmit = (e) => {
    e.preventDefault()
    sendMessage()
  }

  const positionClass = liftForMobileNav
    ? 'bottom-20 right-4 lg:bottom-6 lg:right-6'
    : 'bottom-5 right-4 sm:right-6'

  const showStarters = messages.length === 1 && messages[0].mode === 'WELCOME'
  const starters = isHi ? STARTERS.hi : STARTERS.en

  return (
    <div className={`fixed z-40 ${positionClass}`}>
      {open && (
        <section
          aria-label="BuildTrack Assistant"
          className="mb-3 flex h-[min(32rem,calc(100dvh-8.5rem))] w-[calc(100vw-2rem)] max-w-sm flex-col overflow-hidden rounded-2xl border border-ink-200 bg-white shadow-2xl"
        >
          {/* Header */}
          <div className="flex items-center justify-between bg-ink-900 px-4 py-3 text-white">
            <div className="flex min-w-0 items-center gap-2.5">
              <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-brand-600">
                <MessageSquare className="h-4 w-4" />
              </span>
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold">BuildTrack Assistant</p>
                <p className="text-[11px] text-ink-300">
                  {liveAi
                    ? (isHi ? 'लाइव AI सहायता' : 'Live AI assistant')
                    : (isHi ? 'क्विक गाइड और अनुमान' : 'Quick guide & estimator')}
                </p>
              </div>
            </div>
            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={resetChat}
                title={isHi ? 'नई बातचीत' : 'Reset chat'}
                aria-label={isHi ? 'नई बातचीत' : 'Reset chat'}
                className="rounded-lg p-1.5 text-ink-300 hover:bg-ink-800 hover:text-white"
              >
                <RotateCcw className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                title={isHi ? 'बंद करें' : 'Close'}
                aria-label={isHi ? 'बंद करें' : 'Close'}
                className="rounded-lg p-1.5 text-ink-300 hover:bg-ink-800 hover:text-white"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>

          {/* Messages */}
          <div ref={scrollRef} className="flex-1 space-y-3 overflow-y-auto bg-ink-50 p-3.5">
            {messages.map((msg, idx) => (
              <div
                key={idx}
                className={`flex ${msg.role === 'user' ? 'justify-end' : 'justify-start'}`}
              >
                <div
                  className={`max-w-[88%] rounded-2xl px-3.5 py-2.5 text-xs leading-5 ${
                    msg.role === 'user'
                      ? 'rounded-br-sm bg-brand-600 text-white'
                      : msg.error
                        ? 'rounded-bl-sm border border-rose-200 bg-rose-50 text-rose-700'
                        : 'rounded-bl-sm border border-ink-200 bg-white text-ink-800 shadow-sm'
                  }`}
                >
                  <p className="whitespace-pre-line break-words">{withoutEmoji(msg.content)}</p>
                  {msg.note && (
                    <p className="mt-2 border-t border-ink-100 pt-1.5 text-[10px] leading-4 text-ink-500">
                      {withoutEmoji(msg.note)}
                    </p>
                  )}
                </div>
              </div>
            ))}

            {showStarters && (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {starters.map((prompt) => (
                  <button
                    key={prompt}
                    type="button"
                    onClick={() => sendMessage(prompt)}
                    className="rounded-full border border-ink-200 bg-white px-3 py-1.5 text-left text-[11px] font-medium text-ink-700 transition-colors hover:border-brand-400 hover:bg-brand-50 hover:text-brand-800"
                  >
                    {prompt}
                  </button>
                ))}
              </div>
            )}

            {busy && (
              <div className="flex justify-start">
                <div className="rounded-2xl rounded-bl-sm border border-ink-200 bg-white px-3.5 py-2.5 text-xs text-ink-500 shadow-sm">
                  {isHi ? 'जवाब तैयार हो रहा है...' : 'Thinking...'}
                </div>
              </div>
            )}
          </div>

          {/* Input */}
          <form onSubmit={onSubmit} className="flex items-center gap-2 border-t border-ink-200 bg-white p-2.5">
            <input
              ref={inputRef}
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              maxLength={800}
              placeholder={isHi ? 'खर्च या निर्माण से जुड़ा सवाल लिखें...' : 'Ask about cost, materials, or BuildTrack...'}
              className="min-w-0 flex-1 rounded-xl border border-ink-200 bg-ink-50 px-3 py-2 text-xs text-ink-900 placeholder-ink-400 focus:border-brand-500 focus:bg-white focus:outline-none"
            />
            <button
              type="submit"
              disabled={busy || !input.trim()}
              aria-label={isHi ? 'भेजें' : 'Send'}
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-brand-600 text-white transition-colors hover:bg-brand-700 disabled:opacity-40"
            >
              <Send className="h-4 w-4" />
            </button>
          </form>
        </section>
      )}

      {/* Floating actions */}
      <div className="flex flex-col items-end gap-2">
        <WhatsAppButton />
        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-expanded={open}
          aria-label={open ? (isHi ? 'सहायक बंद करें' : 'Close assistant') : (isHi ? 'BuildTrack सहायक खोलें' : 'Open BuildTrack Assistant')}
          className="inline-flex h-12 items-center gap-2 rounded-full bg-brand-600 px-4 text-sm font-semibold text-white shadow-lg shadow-ink-900/20 transition-all hover:bg-brand-700 focus:outline-none focus:ring-2 focus:ring-brand-400 focus:ring-offset-2"
        >
          {open ? <X className="h-5 w-5" /> : <MessageSquare className="h-5 w-5" />}
          <span className={open ? 'sr-only' : 'hidden sm:inline'}>
            {isHi ? 'सहायक' : 'Ask Assistant'}
          </span>
        </button>
      </div>
    </div>
  )
}
