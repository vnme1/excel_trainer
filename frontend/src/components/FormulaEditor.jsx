import React, { useState } from 'react'
import axios from 'axios'

const PLACEHOLDER = '=SUM(1,2,3) 또는 =IF(10>5,"크다","작다")'

export default function FormulaEditor() {
  const [formula, setFormula] = useState('')
  const [result, setResult] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(false)

  const handleEvaluate = async (e) => {
    e.preventDefault()
    if (!formula.trim()) return

    setLoading(true)
    setError(null)
    setResult(null)

    try {
      const { data } = await axios.post('/api/formula/evaluate', { formula })
      setResult(data)
    } catch (err) {
      setError(err.response?.data?.error ?? '서버 오류가 발생했습니다.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <section style={styles.card}>
      <form onSubmit={handleEvaluate}>
        <label style={styles.label} htmlFor="formula-input">
          수식 입력
        </label>
        <input
          id="formula-input"
          type="text"
          value={formula}
          onChange={(e) => setFormula(e.target.value)}
          placeholder={PLACEHOLDER}
          style={styles.input}
          autoComplete="off"
          spellCheck={false}
        />
        <button type="submit" disabled={loading} style={styles.button}>
          {loading ? '계산 중…' : '계산하기'}
        </button>
      </form>

      {result && (
        <div style={styles.resultBox}>
          <span style={styles.resultLabel}>{result.resultType}</span>
          <span style={styles.resultValue}>{result.result}</span>
        </div>
      )}

      {error && (
        <div style={{ ...styles.resultBox, background: '#fff5f5', borderColor: '#fc8181' }}>
          <span style={{ color: '#c53030' }}>{error}</span>
        </div>
      )}
    </section>
  )
}

const styles = {
  card: {
    background: '#fff',
    borderRadius: 12,
    padding: '1.5rem',
    boxShadow: '0 1px 4px rgba(0,0,0,.08)',
  },
  label: {
    display: 'block',
    fontWeight: 600,
    marginBottom: '0.5rem',
    fontSize: '0.875rem',
    color: '#4a5568',
  },
  input: {
    width: '100%',
    padding: '0.625rem 0.875rem',
    fontSize: '1rem',
    fontFamily: 'monospace',
    border: '1.5px solid #cbd5e0',
    borderRadius: 8,
    outline: 'none',
    marginBottom: '0.75rem',
  },
  button: {
    padding: '0.625rem 1.5rem',
    background: '#3182ce',
    color: '#fff',
    border: 'none',
    borderRadius: 8,
    fontWeight: 600,
    fontSize: '0.9rem',
    cursor: 'pointer',
  },
  resultBox: {
    marginTop: '1rem',
    padding: '0.875rem 1rem',
    background: '#f0fff4',
    border: '1.5px solid #68d391',
    borderRadius: 8,
    display: 'flex',
    alignItems: 'center',
    gap: '0.75rem',
  },
  resultLabel: {
    fontSize: '0.75rem',
    fontWeight: 700,
    background: '#c6f6d5',
    color: '#276749',
    padding: '2px 8px',
    borderRadius: 4,
  },
  resultValue: {
    fontFamily: 'monospace',
    fontSize: '1.1rem',
    fontWeight: 600,
  },
}
