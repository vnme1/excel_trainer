import axios from 'axios'

// Vite: import.meta.env.VITE_*  (CRA의 process.env.REACT_APP_* 아님)
const BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

const client = axios.create({
  baseURL: BASE_URL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 10_000,
})

// ─── Rate Limit / 공통 에러 처리 ────────────────────────────────────────────
client.interceptors.response.use(
  (res) => res,
  (err) => {
    const status = err.response?.status

    if (status === 429) {
      // Vercel Firewall 또는 Bucket4j Rate Limit 초과
      const rateLimitErr = new Error('rate_limit')
      rateLimitErr.userMessage =
        '요청이 너무 많습니다. 잠시 후 다시 시도해주세요.'
      return Promise.reject(rateLimitErr)
    }

    if (status === 404) {
      const notFoundErr = new Error('not_found')
      notFoundErr.userMessage = err.response?.data?.error ?? '리소스를 찾을 수 없습니다.'
      return Promise.reject(notFoundErr)
    }

    if (!err.response) {
      const networkErr = new Error('network_error')
      networkErr.userMessage = '서버에 연결할 수 없습니다. 백엔드가 실행 중인지 확인해주세요.'
      return Promise.reject(networkErr)
    }

    return Promise.reject(err)
  }
)

// ─── API 함수 ────────────────────────────────────────────────────────────────

export const problemsApi = {
  list:   ()       => client.get('/api/problems').then((r) => r.data),
  get:    (id)     => client.get(`/api/problems/${id}`).then((r) => r.data),
  submit: (id, body) => client.post(`/api/problems/${id}/submit`, body).then((r) => r.data),
}

export const analyticsApi = {
  get: (userId) => client.get('/api/analytics', { params: { userId } }).then((r) => r.data),
}

export default client
