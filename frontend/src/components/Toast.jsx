import React from 'react'

const ICONS = { success: '✓', error: '✕', warning: '⚠', info: 'ℹ' }

const BG = {
  success: '#22c55e',
  error:   '#ef4444',
  warning: '#f59e0b',
  info:    '#3b82f6',
}

export default function ToastContainer({ toasts, onDismiss }) {
  return (
    <div style={styles.container}>
      {toasts.map((t) => (
        <div
          key={t.id}
          style={{ ...styles.toast, background: BG[t.type] ?? BG.info }}
          onClick={() => onDismiss(t.id)}
          role="alert"
        >
          <span style={styles.icon}>{ICONS[t.type]}</span>
          <span style={styles.msg}>{t.message}</span>
        </div>
      ))}
    </div>
  )
}

const styles = {
  container: {
    position: 'fixed',
    top: 20,
    right: 20,
    display: 'flex',
    flexDirection: 'column',
    gap: 10,
    zIndex: 9999,
  },
  toast: {
    display: 'flex',
    alignItems: 'center',
    gap: 10,
    padding: '12px 18px',
    borderRadius: 10,
    color: '#fff',
    fontWeight: 600,
    fontSize: '0.9rem',
    boxShadow: '0 4px 16px rgba(0,0,0,.18)',
    cursor: 'pointer',
    animation: 'toastIn 0.3s ease',
    maxWidth: 360,
  },
  icon: { fontSize: '1.1rem', flexShrink: 0 },
  msg:  { lineHeight: 1.4 },
}
