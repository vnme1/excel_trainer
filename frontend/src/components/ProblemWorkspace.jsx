import React, { useEffect, useRef, useState } from 'react'
import SpreadsheetGrid from './SpreadsheetGrid.jsx'
import { problemsApi } from '../api/client.js'
import { getOrCreateUserId } from '../utils/userId.js'

const DIFFICULTY_LABEL = ['', '★☆☆☆☆', '★★☆☆☆', '★★★☆☆', '★★★★☆', '★★★★★']

export default function ProblemWorkspace({ problemId, onResult }) {
  const [problem,        setProblem]        = useState(null)
  const [formula,        setFormula]        = useState('')
  const [isArrayFormula, setIsArrayFormula] = useState(false)
  const [result,         setResult]         = useState(null)
  const [loading,        setLoading]        = useState(false)
  const [error,          setError]          = useState(null)
  const startRef = useRef(Date.now())

  // 문제 변경 시 → 모든 상태 초기화 (시트 데이터도 rawData로 리셋)
  useEffect(() => {
    setProblem(null)
    setFormula('')
    setIsArrayFormula(false)
    setResult(null)
    setError(null)
    startRef.current = Date.now()

    problemsApi.get(problemId)
      .then(setProblem)
      .catch((e) => setError(e.userMessage ?? '문제를 불러오지 못했습니다.'))
  }, [problemId])

  // ── Ctrl+Shift+Enter: 배열 수식 전환 ─────────────────────────────────────
  const handleKeyDown = (e) => {
    if (e.ctrlKey && e.shiftKey && e.key === 'Enter') {
      e.preventDefault()
      const raw = formula.trim()
      if (!raw) return
      if (isArrayFormula) {
        // 해제: {=...} → 내부 수식만 남김
        setIsArrayFormula(false)
        setFormula(raw.startsWith('{=') && raw.endsWith('}') ? raw.slice(2, -1) : raw)
      } else {
        // 설정: =... → {=...}
        setIsArrayFormula(true)
        setFormula('{' + (raw.startsWith('=') ? raw : '=' + raw) + '}')
      }
    }
  }

  const handleFormulaChange = (e) => {
    const v = e.target.value
    setFormula(v)
    if (isArrayFormula && !(v.startsWith('{=') && v.endsWith('}'))) {
      setIsArrayFormula(false)
    }
  }

  const handleSubmit = async (e) => {
    e.preventDefault()
    if (!formula.trim() || loading) return
    setLoading(true)
    setResult(null)
    try {
      const res = await problemsApi.submit(problemId, {
        formula,
        userId: getOrCreateUserId(),
        elapsedMs: Date.now() - startRef.current,
      })
      setResult(res)
      onResult?.(res)
    } catch (err) {
      const msg = err.userMessage ?? err.response?.data?.error ?? '채점 중 오류가 발생했습니다.'
      setResult({ correct: false, message: msg, hint: null })
      onResult?.({ correct: false })
    } finally {
      setLoading(false)
    }
  }

  if (error)    return <div style={s.errorBox}>{error}</div>
  if (!problem) return <div style={s.loading}>문제 불러오는 중...</div>

  // 정답 셀: 백엔드가 지문에서 추출해 내려줌 (없으면 null)
  const answerCell = problem.answerCell ?? null

  return (
    <div style={s.workspace}>

      {/* ── 왼쪽: 지시사항 패널 (PDF 느낌) ──────────────────────────────── */}
      <aside style={s.leftPanel}>
        <div style={s.metaRow}>
          <span style={s.categoryBadge}>{problem.category}</span>
          <span style={s.diffLabel}>{DIFFICULTY_LABEL[problem.difficulty]}</span>
        </div>

        <div style={s.examLabel}>계산작업</div>
        <h2 style={s.title}>{problem.title}</h2>
        <hr style={s.divider} />

        <div style={s.sectionLabel}>▶ 작업 지시사항</div>
        <div style={s.description}>{problem.description}</div>

        {answerCell && (
          <div style={s.answerCellInfo}>
            <span style={s.answerCellIcon}>🎯</span>
            정답 입력 셀: <strong style={s.answerCellRef}>{answerCell}</strong>
          </div>
        )}

        <div style={s.shortcutHint}>
          <span>⌨</span>
          배열 수식은&nbsp;
          <kbd style={s.kbd}>Ctrl</kbd>+<kbd style={s.kbd}>Shift</kbd>+<kbd style={s.kbd}>Enter</kbd>
        </div>
      </aside>

      {/* ── 오른쪽: 실습 시트 ────────────────────────────────────────────── */}
      <main style={s.rightPanel}>

        {/* 수식 입력줄 (엑셀 스타일) */}
        <form onSubmit={handleSubmit} style={s.formulaBarWrapper}>
          <div style={{
            ...s.formulaBar,
            ...(isArrayFormula ? s.formulaBarArray : {}),
          }}>
            <span style={s.fxLabel}>{isArrayFormula ? '{fx}' : 'fx'}</span>

            {/* 정답 셀 주소 — 백엔드에서 추출한 값 사용, 없으면 '-' */}
            <span style={{
              ...s.cellAddr,
              ...(answerCell ? s.cellAddrActive : {}),
            }}>
              {answerCell ?? '-'}
            </span>

            <div style={s.barSep} />

            <input
              type="text"
              value={formula}
              onChange={handleFormulaChange}
              onKeyDown={handleKeyDown}
              placeholder={`=수식 입력${answerCell ? ` (정답: ${answerCell} 셀)` : ''}  ·  배열 수식: Ctrl+Shift+Enter`}
              style={{
                ...s.formulaInput,
                ...(isArrayFormula ? s.formulaInputArray : {}),
              }}
              autoComplete="off"
              spellCheck={false}
              disabled={loading}
            />

            <button
              type="submit"
              style={{
                ...s.submitBtn,
                ...(loading || !formula.trim() ? s.submitDisabled : {}),
              }}
              disabled={loading || !formula.trim()}
            >
              {loading ? '채점 중…' : '제출'}
            </button>
          </div>

          {isArrayFormula && (
            <div style={s.arrayBadge}>
              🔢 배열 수식 모드 — Ctrl+Shift+Enter를 다시 누르면 해제
            </div>
          )}
        </form>

        {/* 실제 데이터 시트 — rawData를 그대로 렌더링, answerCell 강조 */}
        <div style={s.sheetWrapper}>
          <div style={s.sheetLabel}>[표1] 데이터 시트</div>
          {/* key={problemId}로 문제 변경 시 SpreadsheetGrid 완전 리셋 */}
          <SpreadsheetGrid
            key={problemId}
            rawData={problem.rawData}
            answerCell={answerCell}
          />
        </div>

        {/* 채점 결과 */}
        {result && (
          <div style={{
            ...s.resultBox,
            ...(result.correct ? s.resultCorrect : s.resultWrong),
          }}>
            <div style={s.resultTitle}>
              {result.correct ? '✓ 정답입니다!' : '✕ 오답입니다'}
            </div>
            {result.resultValue   && <div>계산 결과: <strong>{result.resultValue}</strong></div>}
            {result.expectedValue && <div>정답: <strong>{result.expectedValue}</strong></div>}
            {result.hint          && <div style={s.hint}>{result.hint}</div>}
          </div>
        )}
      </main>
    </div>
  )
}

// ── 스타일 ────────────────────────────────────────────────────────────────────
const s = {
  workspace: {
    display: 'flex',
    height: 'calc(100vh - 120px)',
    border: '1px solid #d1d5db',
    borderRadius: 10,
    overflow: 'hidden',
    background: '#fff',
    boxShadow: '0 2px 8px rgba(0,0,0,.06)',
  },

  // ── 왼쪽 지시사항 패널 ───────────────────────────────────────────────────
  leftPanel: {
    width: '38%',
    minWidth: 280,
    maxWidth: 400,
    borderRight: '2px solid #e2e8f0',
    overflowY: 'auto',
    padding: '1.4rem',
    display: 'flex',
    flexDirection: 'column',
    gap: '0.8rem',
    background: '#fafafa',
  },

  metaRow: {
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  categoryBadge: {
    background: '#dbeafe',
    color: '#1d4ed8',
    padding: '3px 10px',
    borderRadius: 20,
    fontSize: '0.78rem',
    fontWeight: 700,
  },
  diffLabel: { color: '#f59e0b', fontSize: '0.95rem' },

  examLabel: {
    fontSize: '0.7rem',
    fontWeight: 700,
    color: '#9ca3af',
    letterSpacing: 1,
    textTransform: 'uppercase',
  },
  title: {
    fontSize: '1rem',
    fontWeight: 700,
    margin: 0,
    color: '#111827',
    lineHeight: 1.4,
  },
  divider: { border: 'none', borderTop: '1.5px solid #e2e8f0', margin: '2px 0' },

  sectionLabel: {
    fontSize: '0.74rem',
    fontWeight: 700,
    color: '#374151',
    letterSpacing: 0.5,
  },
  description: {
    background: '#fff',
    border: '1px solid #e2e8f0',
    borderLeft: '4px solid #2563eb',
    borderRadius: '0 6px 6px 0',
    padding: '12px 14px',
    fontSize: '0.88rem',
    lineHeight: 1.8,
    color: '#1f2937',
  },

  answerCellInfo: {
    display: 'flex',
    alignItems: 'center',
    gap: 6,
    background: '#fff7ed',
    border: '1px solid #fed7aa',
    borderRadius: 8,
    padding: '8px 12px',
    fontSize: '0.85rem',
    color: '#9a3412',
  },
  answerCellIcon: { fontSize: '1rem' },
  answerCellRef: { color: '#c2410c', fontSize: '1rem' },

  shortcutHint: {
    display: 'flex',
    alignItems: 'center',
    gap: 5,
    flexWrap: 'wrap',
    fontSize: '0.74rem',
    color: '#6b7280',
    background: '#f1f5f9',
    border: '1px solid #e2e8f0',
    borderRadius: 6,
    padding: '7px 10px',
    marginTop: 'auto',
  },
  kbd: {
    background: '#e5e7eb',
    border: '1px solid #9ca3af',
    borderRadius: 3,
    padding: '1px 5px',
    fontSize: '0.72rem',
    fontFamily: 'monospace',
    fontWeight: 700,
  },

  // ── 오른쪽 실습 시트 ─────────────────────────────────────────────────────
  rightPanel: {
    flex: 1,
    display: 'flex',
    flexDirection: 'column',
    overflow: 'hidden',
    background: '#fff',
  },

  formulaBarWrapper: { flexShrink: 0 },

  formulaBar: {
    display: 'flex',
    alignItems: 'center',
    background: '#f9fafb',
    borderBottom: '1.5px solid #d1d5db',
    padding: '5px 10px',
    minHeight: 42,
    gap: 0,
  },
  formulaBarArray: {
    background: '#eff6ff',
    borderBottom: '1.5px solid #93c5fd',
  },

  fxLabel: {
    fontStyle: 'italic',
    fontWeight: 700,
    color: '#2563eb',
    fontSize: '0.9rem',
    minWidth: 36,
    textAlign: 'center',
    fontFamily: 'serif',
    flexShrink: 0,
  },
  cellAddr: {
    fontSize: '0.78rem',
    color: '#6b7280',
    background: '#e5e7eb',
    padding: '2px 8px',
    borderRadius: 4,
    fontFamily: 'monospace',
    flexShrink: 0,
    minWidth: 36,
    textAlign: 'center',
  },
  cellAddrActive: {
    background: '#fff7ed',
    color: '#c2410c',
    border: '1px solid #fed7aa',
    fontWeight: 700,
  },
  barSep: {
    width: 1,
    height: 20,
    background: '#d1d5db',
    margin: '0 10px',
    flexShrink: 0,
  },
  formulaInput: {
    flex: 1,
    border: 'none',
    outline: 'none',
    background: 'transparent',
    fontFamily: 'monospace',
    fontSize: '0.93rem',
    padding: '4px 0',
    color: '#1f2937',
  },
  formulaInputArray: { color: '#1d4ed8', fontWeight: 600 },

  submitBtn: {
    padding: '7px 18px',
    background: '#2563eb',
    color: '#fff',
    border: 'none',
    borderRadius: 6,
    fontWeight: 700,
    cursor: 'pointer',
    flexShrink: 0,
    fontSize: '0.85rem',
    marginLeft: 8,
  },
  submitDisabled: { background: '#93c5fd', cursor: 'not-allowed' },

  arrayBadge: {
    background: '#eff6ff',
    borderBottom: '1px solid #bfdbfe',
    padding: '4px 14px',
    fontSize: '0.75rem',
    color: '#1d4ed8',
    fontWeight: 600,
  },

  sheetWrapper: {
    flex: 1,
    minHeight: 0,          // flex 컨테이너에서 overflow 클리핑 방지 (필수)
    overflowY: 'auto',
    padding: '0.8rem 1rem',
    display: 'flex',
    flexDirection: 'column',
    gap: 6,
  },
  sheetLabel: {
    fontSize: '0.78rem',
    fontWeight: 600,
    color: '#6b7280',
  },

  resultBox: {
    margin: '0 1rem 1rem',
    borderRadius: 10,
    padding: '12px 16px',
    display: 'flex',
    flexDirection: 'column',
    gap: 6,
    fontSize: '0.9rem',
    flexShrink: 0,
  },
  resultCorrect: {
    background: '#f0fdf4',
    border: '1.5px solid #86efac',
    color: '#166534',
  },
  resultWrong: {
    background: '#fef2f2',
    border: '1.5px solid #fca5a5',
    color: '#991b1b',
  },
  resultTitle: { fontWeight: 700, fontSize: '1rem' },
  hint: {
    marginTop: 4,
    color: '#92400e',
    background: '#fffbeb',
    padding: '6px 10px',
    borderRadius: 6,
    fontSize: '0.85rem',
  },

  loading:  { textAlign: 'center', padding: '3rem', color: '#6b7280' },
  errorBox: { background: '#fef2f2', color: '#b91c1c', padding: '12px', borderRadius: 8, margin: '1rem' },
}
