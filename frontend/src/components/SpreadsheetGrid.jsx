import React, { useEffect, useState } from 'react'

/**
 * rawData (List<Map<CellRef, value>>) → Excel 유사 그리드 렌더링
 *
 * Props:
 *   rawData    - 백엔드에서 내려주는 셀 데이터 배열 ([{"A1":"이름","B1":"점수"}, ...])
 *   answerCell - 정답 입력 셀 참조 (예: "F2"). 데이터 범위 밖이어도 그리드를 확장하여 표시.
 */
export default function SpreadsheetGrid({ rawData, answerCell }) {
  // useState + useEffect: React 18 Concurrent Mode에서 useMemo는 버릴 수 있으므로
  // 명시적 effect로 rawData 변경 시 그리드를 안정적으로 갱신한다.
  const [gridData, setGridData] = useState(() =>
    buildMatrix(rawData ?? [], parseCell(answerCell))
  )

  useEffect(() => {
    setGridData(buildMatrix(rawData ?? [], parseCell(answerCell)))
  }, [rawData, answerCell])

  const { matrix, colHeaders, rowHeaders } = gridData
  const answerCoords = parseCell(answerCell)

  if (!matrix.length) return (
    <div style={styles.empty}>데이터를 불러오는 중…</div>
  )

  return (
    <div style={styles.wrapper}>
      <table style={styles.table}>
        <thead>
          <tr>
            <th style={styles.cornerCell} />
            {colHeaders.map((h, ci) => (
              <th
                key={h}
                style={{
                  ...styles.colHeader,
                  ...(answerCoords && ci === answerCoords.col ? styles.colHeaderAnswer : {}),
                }}
              >
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {matrix.map((row, ri) => (
            <tr key={ri}>
              <td
                style={{
                  ...styles.rowHeader,
                  ...(answerCoords && ri === answerCoords.row ? styles.rowHeaderAnswer : {}),
                }}
              >
                {rowHeaders[ri]}
              </td>
              {row.map((cell, ci) => {
                const isAnswer = answerCoords
                  && ri === answerCoords.row
                  && ci === answerCoords.col
                return (
                  <td
                    key={ci}
                    style={{
                      ...styles.cell,
                      ...(isAnswer ? styles.cellAnswer : {}),
                    }}
                    title={isAnswer ? `정답 입력 셀: ${answerCell}` : undefined}
                  >
                    {isAnswer
                      ? <span style={styles.answerPlaceholder}>← 정답 입력</span>
                      : cell}
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>

      {answerCell && (
        <div style={styles.answerNote}>
          정답 셀: <strong>{answerCell}</strong> — 위 주황색 셀에 해당하는 수식을 아래 입력창에 작성하세요
        </div>
      )}
    </div>
  )
}

// ─── rawData → 2D 배열 변환 ──────────────────────────────────────────────────
/**
 * answerCoords를 함께 받아 데이터 범위 밖 answerCell도 그리드에 포함시킨다.
 * 예) 데이터가 A1:D7이고 answerCell이 F2면 F 컬럼까지 그리드 확장.
 *
 * 빈 rawData이면 빈 matrix를 반환 — 이 경우 컴포넌트가 로딩 상태를 표시한다.
 */
function buildMatrix(rawData, answerCoords) {
  const grid = {}
  let maxRow = -1, maxCol = -1  // -1 초기값: 데이터가 없으면 matrix를 비워 반환

  for (const rowObj of rawData) {
    for (const [ref, value] of Object.entries(rowObj)) {
      const col = ref.charCodeAt(0) - 65          // A=0, B=1 ...
      const row = parseInt(ref.slice(1), 10) - 1  // 1-indexed → 0-indexed
      if (col < 0 || row < 0) continue            // 잘못된 참조 무시
      if (!grid[row]) grid[row] = {}
      grid[row][col] = value != null ? String(value) : ''
      maxRow = Math.max(maxRow, row)
      maxCol = Math.max(maxCol, col)
    }
  }

  // 데이터가 전혀 없으면 빈 결과 반환 (로딩 중 상태)
  if (maxRow < 0) return { matrix: [], colHeaders: [], rowHeaders: [] }

  // answerCell이 데이터 범위 밖이면 그리드 경계를 확장
  if (answerCoords) {
    maxRow = Math.max(maxRow, answerCoords.row)
    maxCol = Math.max(maxCol, answerCoords.col)
  }

  const matrix = []
  for (let r = 0; r <= maxRow; r++) {
    const row = []
    for (let c = 0; c <= maxCol; c++) {
      row.push(grid[r]?.[c] ?? '')
    }
    matrix.push(row)
  }

  const colHeaders = Array.from({ length: maxCol + 1 }, (_, i) =>
    String.fromCharCode(65 + i)
  )
  const rowHeaders = Array.from({ length: maxRow + 1 }, (_, i) => i + 1)

  return { matrix, colHeaders, rowHeaders }
}

/** "F2" → { row: 1, col: 5 }  (0-indexed). 파싱 실패 시 null 반환. */
function parseCell(ref) {
  if (!ref) return null
  const m = ref.match(/^([A-Z])(\d+)$/)
  if (!m) return null
  return {
    col: m[1].charCodeAt(0) - 65,
    row: parseInt(m[2], 10) - 1,
  }
}

// ─── Styles ──────────────────────────────────────────────────────────────────
const styles = {
  empty: {
    padding: '1.5rem',
    textAlign: 'center',
    color: '#9ca3af',
    fontSize: '0.85rem',
  },
  wrapper: {
    overflowX: 'auto',
    border: '1px solid #d1d5db',
    borderRadius: 8,
  },
  table: {
    borderCollapse: 'collapse',
    fontSize: '0.85rem',
    minWidth: 400,
    tableLayout: 'auto',
  },
  cornerCell: {
    background: '#f3f4f6',
    border: '1px solid #d1d5db',
    width: 36,
    minWidth: 36,
  },
  colHeader: {
    background: '#f3f4f6',
    border: '1px solid #d1d5db',
    padding: '4px 12px',
    fontWeight: 700,
    textAlign: 'center',
    color: '#374151',
    minWidth: 80,
  },
  colHeaderAnswer: {
    background: '#fff7ed',
    color: '#c2410c',
  },
  rowHeader: {
    background: '#f3f4f6',
    border: '1px solid #d1d5db',
    padding: '4px 8px',
    fontWeight: 700,
    textAlign: 'center',
    color: '#374151',
    width: 36,
  },
  rowHeaderAnswer: {
    background: '#fff7ed',
    color: '#c2410c',
  },
  cell: {
    border: '1px solid #d1d5db',
    padding: '5px 12px',
    background: '#fff',
    whiteSpace: 'nowrap',
  },
  cellAnswer: {
    background: '#fff7ed',
    border: '2px solid #f97316',
    fontWeight: 600,
  },
  answerPlaceholder: {
    color: '#f97316',
    fontSize: '0.78rem',
    fontStyle: 'italic',
  },
  answerNote: {
    padding: '5px 10px',
    fontSize: '0.75rem',
    color: '#9a3412',
    background: '#fff7ed',
    borderTop: '1px solid #fed7aa',
    borderRadius: '0 0 8px 8px',
  },
}
