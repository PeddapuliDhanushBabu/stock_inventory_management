import { useState, type FormEvent } from 'react'
import { FiCheckCircle, FiMail, FiShield, FiCalendar } from 'react-icons/fi'

type Settings = {
  email: string
  verified: boolean
  connected: boolean
  local: boolean
  status: string
  lastSent: string
  config: { monthly: boolean; alerts: boolean }
}
type Props = {
  api: (
    path: string,
    token: string,
    method?: string,
    body?: unknown,
  ) => Promise<any>
  token: string
  initial: Settings
}

export function PersonalSettings({ api, token, initial }: Props) {
  const [account, set] = useState(initial)
  const [message, note] = useState(''),
    [error, fail] = useState(''),
    [busy, lock] = useState(false),
    [sent, codeSent] = useState(false)
  const [edit, change] = useState(false)
  async function perform(path: string, body?: unknown, method = 'POST') {
    if (busy) return
    note('')
    fail('')
    lock(true)
    try {
      const result = await api(path, token, method, body)
      set(await api('automation', token))
      note(result.message || 'Saved.')
      return true
    } catch (e) {
      fail((e as Error).message)
      return false
    } finally {
      lock(false)
    }
  }
  async function connect(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const f = e.currentTarget
    const fields = new FormData(f)
    f.reset()
    if (
      await perform('account/gmail', {
        password: fields.get('password'),
        remember: fields.has('remember'),
      })
    )
      change(false)
  }
  async function verify(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    const code = new FormData(e.currentTarget).get('code')
    if (
      await perform('auth/email/' + (sent ? 'confirm' : 'request'), {
        email: account.email,
        purpose: 'VERIFY',
        code,
      })
    )
      codeSent(!sent)
  }
  return (
    <div className="personal">
      {import.meta.env.VITE_CLOUD ? <article><h3>My account</h3><p>{account.email}</p><p>Use Reports to download your workbook. Automatic email and password recovery are unavailable on this free server.</p></article> : <>
      <article>
        <h3>
          <FiMail /> My email
        </h3>
        <p>{account.email}</p>
        {!account.verified && (
          <p>
            Finish setup by connecting Gmail and confirming your address.
            Password recovery needs an active email sender.
          </p>
        )}
        <p>
          {account.connected ? 'Sender configured' : 'No sender connected'} ·{' '}
          {account.verified ? 'Email verified' : 'Email unverified'}
        </p>
        {account.local && account.connected && (
          <>
            <button
              className="quiet"
              disabled={busy}
              onClick={() => change(!edit)}
            >
              {edit ? 'Cancel' : 'Change Gmail connection'}
            </button>
            <button
              className="quiet"
              disabled={busy}
              onClick={() =>
                confirm(
                  'Disconnect saved Gmail? Reports and password recovery require a sender.',
                ) && perform('account/gmail', undefined, 'DELETE')
              }
            >
              Disconnect
            </button>
          </>
        )}
        {account.local && (!account.connected || edit) && (
          <form onSubmit={connect}>
            <label>
              Gmail app password
              <input
                required
                autoComplete="off"
                type="password"
                name="password"
                placeholder="16 characters"
                maxLength={32}
              />
            </label>
            <p>
              Use a{' '}
              <a
                href="https://myaccount.google.com/apppasswords"
                target="_blank"
                rel="noreferrer"
              >
                Google app password
              </a>{' '}
              for the email above. Keep your normal Gmail password private.
            </p>
            <label className="preference">
              <input type="checkbox" name="remember" />
              Remember on this Windows account using Windows encryption
            </label>
            <button disabled={busy}>Connect Gmail</button>
          </form>
        )}
        {!account.local && !account.connected && (
          <p>
            Gmail setup is available in the personal Windows workspace. The demo
            does not send email.
          </p>
        )}
        {account.connected && !account.verified && (
          <form onSubmit={verify}>
            <h3>
              <FiShield /> Verify email
            </h3>
            {sent && (
              <label>
                Code from your inbox
                <input name="code" required autoComplete="one-time-code" />
              </label>
            )}
            <button disabled={busy}>
              {sent ? 'Confirm code' : 'Send verification code'}
            </button>
            {sent && (
              <button
                type="button"
                disabled={busy}
                className="quiet"
                onClick={() => codeSent(false)}
              >
                Start again
              </button>
            )}
          </form>
        )}
      </article>
      <div aria-live="polite">
        {busy && <p>Working…</p>}
        {error && <p role="alert">{error}</p>}
        {message && (
          <p>
            <FiCheckCircle /> {message}
          </p>
        )}
      </div>
      <article>
        <h3>
          <FiCalendar /> Automatic reports
        </h3>
        <p>
          <b>{account.status}</b>
        </p>
        {(['monthly', 'alerts'] as const).map((key) => (
          <label key={key} className="preference">
            <input
              type="checkbox"
              disabled={busy}
              checked={account.config[key]}
              onChange={(e) =>
                perform(
                  'automation',
                  { ...account.config, [key]: e.target.checked },
                  'PUT',
                )
              }
            />
            {key === 'monthly'
              ? 'Monthly Excel report'
              : 'Daily stock and expiry alerts'}
          </label>
        ))}
        <p>
          After 8 AM on the first day of each month, Stoq sends the previous
          month’s workbook. Keep the server running. It checks for missed
          reports on restart.
        </p>
        <p>Last monthly delivery · {account.lastSent}</p>
        <button
          disabled={busy || !account.verified || !account.connected}
          onClick={() => perform('automation/sample')}
        >
          Email me a preview
        </button>
      </article>
      </>}
      <article>
        <h3>Account sessions</h3>
        <p>
          End all active sign-ins, including this browser. You can sign in again
          with your password.
        </p>
        <button
          disabled={busy}
          onClick={async () => {
            if (!window.confirm('Sign out on every device?')) return
            try {
              await api('account/signout-all', token, 'POST')
              sessionStorage.removeItem('stoq')
              window.location.reload()
            } catch (e) {
              fail((e as Error).message)
            }
          }}
        >
          Sign out everywhere
        </button>
      </article>
    </div>
  )
}
