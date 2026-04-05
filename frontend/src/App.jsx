import React, { useEffect, useState } from 'react'
import ProblemWorkspace from './components/ProblemWorkspace.jsx'
import Dashboard from './components/Dashboard.jsx'
import ToastContainer from './components/Toast.jsx'
import { problemsApi } from './api/client.js'
import { useToast } from './hooks/useToast.js'

const NAV = ['문제 풀기', '내 분석']

export default function App() {
  const [tab,         setTab]         = useState(0)         // 0: 문제, 1: 대시보드
  const [problems,    setProblems]    = useState([])
  const [currentIdx,  setCurrentIdx]  = useState(0)
  const { toasts, show, dismiss }     = useToast()

  useEffect(() => {
    problemsApi.list()
      .then(setProblems)
      .catch((e) => show(e.userMessage ?? '문제 목록 로드 실패', 'error'))
  }, [])

  const handleResult = (res) => {
    if (res.correct) {
      show('정답입니다! 🎉', 'success')
    } else if (res.message?.includes('오류')) {
      show(res.hint ?? res.message, 'warning')
    } else {
      show('오답입니다. 힌트를 참고해보세요.', 'error')
    }
  }

  const currentProblemId = problems[currentIdx]?.id

  return (
    <>
      <ToastContainer toasts={toasts} onDismiss={dismiss} />

      <div style={styles.layout}>
        {/* ── 사이드바 ── */}
        <aside style={styles.sidebar}>
          <div style={styles.logo}>Excel Trainer</div>

          {/* 탭 네비게이션 */}
          <nav style={styles.nav}>
            {NAV.map((label, i) => (
              <button
                key={i}
                onClick={() => setTab(i)}
                style={{ ...styles.navBtn, ...(tab === i ? styles.navActive : {}) }}
              >
                {label}
              </button>
            ))}
          </nav>

          {/* 문제 목록 */}
          {tab === 0 && (
            <div style={styles.problemList}>
              {problems.map((p, i) => (
                <button
                  key={p.id}
                  onClick={() => setCurrentIdx(i)}
                  style={{
                    ...styles.problemBtn,
                    ...(i === currentIdx ? styles.problemActive : {}),
                  }}
                >
                  <span style={styles.problemNum}>#{p.id}</span>
                  <span style={styles.problemTitle}>{p.title}</span>
                  <span style={styles.problemDiff}>{'★'.repeat(p.difficulty)}</span>
                </button>
              ))}
            </div>
          )}
        </aside>

        {/* ── 메인 콘텐츠 ── */}
        <main style={styles.main}>
          {tab === 0 && currentProblemId != null && (
            <>
              <div style={styles.progressBar}>
                <span style={styles.progressText}>
                  {currentIdx + 1} / {problems.length}
                </span>
                <div style={styles.progressBg}>
                  <div style={{
                    ...styles.progressFill,
                    width: `${((currentIdx + 1) / problems.length) * 100}%`,
                  }} />
                </div>
              </div>

              <ProblemWorkspace
                key={currentProblemId}
                problemId={currentProblemId}
                onResult={handleResult}
              />

              <div style={styles.pagination}>
                <button
                  style={styles.pageBtn}
                  onClick={() => setCurrentIdx((i) => Math.max(0, i - 1))}
                  disabled={currentIdx === 0}
                >
                  ← 이전
                </button>
                <button
                  style={styles.pageBtn}
                  onClick={() => setCurrentIdx((i) => Math.min(problems.length - 1, i + 1))}
                  disabled={currentIdx === problems.length - 1}
                >
                  다음 →
                </button>
              </div>
            </>
          )}

          {tab === 1 && <Dashboard />}
        </main>
      </div>
    </>
  )
}

const styles = {
  layout:        { display: 'flex', minHeight: '100vh' },
  sidebar:       { width: 260, background: '#1e293b', color: '#f1f5f9', display: 'flex', flexDirection: 'column', padding: '1.5rem 1rem', gap: '1rem', flexShrink: 0 },
  logo:          { fontWeight: 800, fontSize: '1.1rem', color: '#38bdf8', letterSpacing: '.5px', padding: '0 4px 8px', borderBottom: '1px solid #334155' },
  nav:           { display: 'flex', gap: 6 },
  navBtn:        { flex: 1, padding: '8px 4px', background: 'transparent', border: '1px solid #334155', borderRadius: 6, color: '#94a3b8', cursor: 'pointer', fontSize: '0.8rem', fontWeight: 600 },
  navActive:     { background: '#0ea5e9', borderColor: '#0ea5e9', color: '#fff' },
  problemList:   { display: 'flex', flexDirection: 'column', gap: 4, overflowY: 'auto', flex: 1 },
  problemBtn:    { display: 'flex', flexDirection: 'column', gap: 2, padding: '10px 10px', background: 'transparent', border: '1px solid transparent', borderRadius: 8, cursor: 'pointer', textAlign: 'left', color: '#cbd5e1' },
  problemActive: { background: '#0f172a', borderColor: '#38bdf8', color: '#f1f5f9' },
  problemNum:    { fontSize: '0.7rem', color: '#64748b' },
  problemTitle:  { fontSize: '0.82rem', fontWeight: 600, lineHeight: 1.3 },
  problemDiff:   { fontSize: '0.7rem', color: '#f59e0b' },
  main:          { flex: 1, padding: '1.2rem 1.4rem', background: '#f8fafc', overflowY: 'auto' },
  progressBar:   { display: 'flex', alignItems: 'center', gap: 12, marginBottom: '1.2rem' },
  progressText:  { fontSize: '0.8rem', color: '#6b7280', flexShrink: 0 },
  progressBg:    { flex: 1, height: 6, background: '#e5e7eb', borderRadius: 3, overflow: 'hidden' },
  progressFill:  { height: '100%', background: '#0ea5e9', borderRadius: 3, transition: 'width .4s ease' },
  pagination:    { display: 'flex', justifyContent: 'space-between', marginTop: '1.5rem' },
  pageBtn:       { padding: '8px 20px', background: '#fff', border: '1.5px solid #d1d5db', borderRadius: 8, cursor: 'pointer', fontWeight: 600, color: '#374151' },
}
