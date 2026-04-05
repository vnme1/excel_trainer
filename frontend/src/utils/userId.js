const KEY = 'et_user_id'

/**
 * 익명 사용자 UUID를 localStorage에서 가져오거나 새로 생성한다.
 * 실명·이메일 등 개인정보를 서버로 전송하지 않는다.
 */
export function getOrCreateUserId() {
  let id = localStorage.getItem(KEY)
  if (!id) {
    id = crypto.randomUUID()
    localStorage.setItem(KEY, id)
  }
  return id
}
