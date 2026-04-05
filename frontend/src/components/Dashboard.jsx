import React, { useEffect, useState } from 'react'
import { analyticsApi } from '../api/client.js'
import { getOrCreateUserId } from '../utils/userId.js'

export default function Dashboard() {
  const [data,    setData]    = useState(null)
  const [loading, setLoading] = useState(true)
  const [error,   setError]   = useState(null)

  useEffect(() => {
    analyticsApi.get(getOrCreateUserId())
      .then(setData)
      .catch((e) => setError(e.userMessage ?? '분석 데이터를 불러오지 못했습니다.'))
      .finally(() => setLoading(false))
  }, [])

  if (loading) return <div style={styles.state}>분석 중...</div>
  if (error)   return <div style={{ ...styles.state, color: '#b91c1c' }}>{error}</div>
  if (!data)   return null

  return (
    <section style={styles.dash}>
      <h2 style={styles.h2}>내 학습 분석</h2>

      <div style={styles.summary}>
        <div style={styles.statCard}>
          <div style={styles.statNum}>{data.totalAttempts}</div>
          <div style={styles.statLabel}>총 시도 횟수</div>
        </div>
        <div style={styles.statCard}>
          <div style={styles.statNum}>{data.categories?.length ?? 0}</div>
          <div style={styles.statLabel}>학습한 카테고리</div>
        </div>
      </div>

      {data.suggestion && (
        <div style={styles.suggestion}>
          💡 {data.suggestion}
        </div>
      )}

      <div style={styles.catList}>
        {(data.categories ?? []).map((cat) => (
          <div key={cat.category} style={styles.catCard}>
            <div style={styles.catHeader}>
              <span style={styles.catName}>{cat.category}</span>
              <span style={{
                ...styles.badge,
                background: cat.accuracyRate >= 80 ? '#bbf7d0' : cat.accuracyRate >= 50 ? '#fef9c3' : '#fee2e2',
                color:      cat.accuracyRate >= 80 ? '#166534' : cat.accuracyRate >= 50 ? '#854d0e' : '#991b1b',
              }}>
                {cat.accuracyRate}%
              </span>
            </div>
            <div style={styles.barBg}>
              <div style={{ ...styles.barFill, width: `${cat.accuracyRate}%`,
                background: cat.accuracyRate >= 80 ? '#22c55e' : cat.accuracyRate >= 50 ? '#eab308' : '#ef4444',
              }} />
            </div>
            <div style={styles.catMsg}>{cat.message}</div>
          </div>
        ))}
      </div>
    </section>
  )
}

const styles = {
  dash:       { display: 'flex', flexDirection: 'column', gap: '1.2rem' },
  h2:         { fontSize: '1.2rem', fontWeight: 700, margin: 0 },
  state:      { textAlign: 'center', padding: '2rem', color: '#6b7280' },
  summary:    { display: 'flex', gap: 12 },
  statCard:   { flex: 1, background: '#f0f9ff', border: '1px solid #bae6fd', borderRadius: 10, padding: '16px', textAlign: 'center' },
  statNum:    { fontSize: '2rem', fontWeight: 700, color: '#0369a1' },
  statLabel:  { fontSize: '0.8rem', color: '#0c4a6e', marginTop: 4 },
  suggestion: { background: '#fffbeb', border: '1px solid #fde68a', borderRadius: 10, padding: '12px 16px', fontSize: '0.9rem', color: '#78350f' },
  catList:    { display: 'flex', flexDirection: 'column', gap: 10 },
  catCard:    { background: '#fff', border: '1px solid #e5e7eb', borderRadius: 10, padding: '14px 16px' },
  catHeader:  { display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 },
  catName:    { fontWeight: 600, fontSize: '0.9rem' },
  badge:      { padding: '2px 10px', borderRadius: 20, fontWeight: 700, fontSize: '0.85rem' },
  barBg:      { height: 8, background: '#f3f4f6', borderRadius: 4, overflow: 'hidden', marginBottom: 8 },
  barFill:    { height: '100%', borderRadius: 4, transition: 'width .6s ease' },
  catMsg:     { fontSize: '0.8rem', color: '#6b7280' },
}
