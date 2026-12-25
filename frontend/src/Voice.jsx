import { useState, useEffect, useRef } from 'react'
import { FiMic } from 'react-icons/fi'
export function Voice({ field }) {
  const [locale, choose] = useState('en-IN')
  const [message, note] = useState('')
  const recognition = useRef(null)
  useEffect(() => () => recognition.current?.abort(), [])
  async function listen() {
    const Speech = window.SpeechRecognition || window.webkitSpeechRecognition
    const unsupported =
      'On-device speech recognition is unavailable. Use keyboard dictation or type your question.'
    if (!Speech || !('processLocally' in Speech.prototype)) {
      note(unsupported)
      return
    }
    try {
      const options = { langs: [locale], processLocally: true }
      if (Speech.available) {
        let status = await Speech.available(options)
        if (
          status === 'downloadable' &&
          Speech.install &&
          window.confirm(
            'Install the browser’s offline speech pack for this language?',
          )
        ) {
          note('Installing local speech pack…')
          if (await Speech.install(options)) status = 'available'
        }
        if (status !== 'available') {
          note(unsupported)
          return
        }
      }
      recognition.current?.abort()
      const r = new Speech()
      recognition.current = r
      r.lang = locale
      r.processLocally = true
      r.onstart = () => note('Listening on this device…')
      r.onerror = () =>
        note(
          'Could not hear a question. Check microphone access and the language pack.',
        )
      r.onresult = (e) => {
        field.current.value = e.results[0][0].transcript
        field.current.focus()
        note('Review your question and press Ask.')
      }
      r.onend = () =>
        note((m) =>
          m === 'Listening on this device…' ? 'Listening stopped.' : m,
        )
      r.start()
    } catch {
      note(unsupported)
    }
  }
  return (
    <div className="voicebox">
      <select
        aria-label="Voice language"
        value={locale}
        onChange={(e) => choose(e.target.value)}
      >
        <option value="en-IN">English (India)</option>
        <option value="en-US">English (US)</option>
        <option value="hi-IN">हिन्दी</option>
        <option value="te-IN">తెలుగు</option>
      </select>
      <button type="button" className="quiet" onClick={listen}>
        <FiMic /> Dictate
      </button>
      <span role="status">{message}</span>
    </div>
  )
}
