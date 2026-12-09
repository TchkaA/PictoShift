import { useState } from 'react'
import { embedMessage, extractMessage } from '../api/client.js'
import { SpinnerIcon, WarningIcon } from './icons.jsx'

/**
 * Дополнительные возможности для PNG: спрятать текст в картинке и прочитать спрятанный.
 * Показывается только когда PNG выбран целью конвертации или сам файл — PNG.
 */
function SteganographyPanel({ file, canEmbed, canExtract, capacity, disabled = false, onEmbedded }) {
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(null)
  const [error, setError] = useState(null)
  const [found, setFound] = useState(null)

  const usedBytes = new TextEncoder().encode(message).length
  const tooLong = capacity !== null && usedBytes > capacity
  const isBusy = busy !== null || disabled

  const handleEmbed = async () => {
    if (isBusy || !message.trim()) return

    setBusy('embed')
    setError(null)
    setFound(null)

    try {
      const blob = await embedMessage(file, message)
      if (!blob.size) throw new Error('Сервер вернул пустой файл.')
      onEmbedded(blob)
    } catch (err) {
      setError(err.message || 'Не удалось спрятать текст.')
    } finally {
      setBusy(null)
    }
  }

  const handleExtract = async () => {
    if (isBusy) return

    setBusy('extract')
    setError(null)
    setFound(null)

    try {
      setFound(await extractMessage(file))
    } catch (err) {
      setError(err.message || 'Не удалось прочитать скрытый текст.')
    } finally {
      setBusy(null)
    }
  }

  return (
    <section className="stego" aria-label="Скрытый текст в PNG">
      <h3 className="stego__title">Скрытый текст</h3>

      {canEmbed && (
        <div className="stego__block">
          <label className="visually-hidden" htmlFor="stego-message">
            Текст, который нужно спрятать в PNG
          </label>
          <textarea
            id="stego-message"
            className="stego__input"
            rows={3}
            placeholder="Текст, который нужно спрятать в PNG"
            value={message}
            onChange={(event) => setMessage(event.target.value)}
            disabled={isBusy}
          />

          <p className={tooLong ? 'stego__hint stego__hint--over' : 'stego__hint'}>
            {capacity === null
              ? 'Ёмкость зависит от размера картинки: 3 бита на пиксель.'
              : `${usedBytes} из ${capacity} байт. Кириллица занимает 2 байта на символ.`}
          </p>

          <button
            type="button"
            className="button button--ghost button--block"
            onClick={handleEmbed}
            disabled={isBusy || !message.trim() || tooLong}
          >
            {busy === 'embed' ? (
              <>
                <SpinnerIcon />
                Прячем…
              </>
            ) : (
              'Спрятать текст и скачать PNG'
            )}
          </button>
        </div>
      )}

      {canExtract && (
        <button
          type="button"
          className="button button--ghost button--block"
          onClick={handleExtract}
          disabled={isBusy}
        >
          {busy === 'extract' ? (
            <>
              <SpinnerIcon />
              Читаем…
            </>
          ) : (
            'Прочитать скрытый текст'
          )}
        </button>
      )}

      {error && (
        <p className="alert alert--error" role="alert">
          <WarningIcon className="alert__icon" />
          <span>{error}</span>
        </p>
      )}

      {found !== null && (
        <div className="stego__found" role="status">
          <p className="stego__found-title">Найденное сообщение</p>
          <p className="stego__found-text">{found}</p>
        </div>
      )}
    </section>
  )
}

export default SteganographyPanel
