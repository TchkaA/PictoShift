import { useState } from 'react'
import { applyWatermark } from '../api/client.js'
import { SpinnerIcon, WarningIcon } from './icons.jsx'

const POSITIONS = [
  { value: 'top_left', label: 'Слева сверху' },
  { value: 'top_right', label: 'Справа сверху' },
  { value: 'center', label: 'По центру' },
  { value: 'bottom_left', label: 'Слева снизу' },
  { value: 'bottom_right', label: 'Справа снизу' },
]

/**
 * Водяной знак: текст поверх картинки с выбором цвета, прозрачности и положения.
 * Результат всегда PNG, размер шрифта сервер подбирает от ширины картинки.
 */
function WatermarkPanel({ file, disabled = false, onWatermarked }) {
  const [text, setText] = useState('')
  const [color, setColor] = useState('#ffffff')
  const [opacity, setOpacity] = useState(50)
  const [position, setPosition] = useState('bottom_right')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const isBusy = busy || disabled

  const handleApply = async () => {
    if (isBusy || !text.trim()) return

    setBusy(true)
    setError(null)

    try {
      const blob = await applyWatermark(file, { text, color, opacity: opacity / 100, position })
      if (!blob.size) throw new Error('Сервер вернул пустой файл.')
      onWatermarked(blob)
    } catch (err) {
      setError(err.message || 'Не удалось нанести водяной знак.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="watermark" aria-label="Водяной знак">
      <h3 className="watermark__title">Водяной знак</h3>

      <div className="watermark__field">
        <label className="watermark__label" htmlFor="watermark-text">
          Текст
        </label>
        <input
          id="watermark-text"
          className="watermark__input"
          type="text"
          placeholder="Например, © MaevDev"
          value={text}
          onChange={(event) => setText(event.target.value)}
          disabled={isBusy}
        />
      </div>

      <div className="watermark__row">
        <div className="watermark__field">
          <label className="watermark__label" htmlFor="watermark-color">
            Цвет
          </label>
          <input
            id="watermark-color"
            className="watermark__color"
            type="color"
            value={color}
            onChange={(event) => setColor(event.target.value)}
            disabled={isBusy}
          />
        </div>

        <div className="watermark__field watermark__field--grow">
          <label className="watermark__label" htmlFor="watermark-opacity">
            Прозрачность <span className="watermark__value">{opacity}%</span>
          </label>
          <input
            id="watermark-opacity"
            className="watermark__range"
            type="range"
            min="0"
            max="100"
            step="5"
            value={opacity}
            onChange={(event) => setOpacity(Number(event.target.value))}
            disabled={isBusy}
          />
        </div>
      </div>

      <div className="watermark__field">
        <label className="watermark__label" htmlFor="watermark-position">
          Положение
        </label>
        <select
          id="watermark-position"
          className="watermark__select"
          value={position}
          onChange={(event) => setPosition(event.target.value)}
          disabled={isBusy}
        >
          {POSITIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
      </div>

      <button
        type="button"
        className="button button--ghost button--block"
        onClick={handleApply}
        disabled={isBusy || !text.trim()}
      >
        {busy ? (
          <>
            <SpinnerIcon />
            Наносим…
          </>
        ) : (
          'Нанести водяной знак'
        )}
      </button>

      <p className="watermark__hint">Результат — PNG, размер текста зависит от ширины картинки.</p>

      {error && (
        <p className="alert alert--error" role="alert">
          <WarningIcon className="alert__icon" />
          <span>{error}</span>
        </p>
      )}
    </section>
  )
}

export default WatermarkPanel
