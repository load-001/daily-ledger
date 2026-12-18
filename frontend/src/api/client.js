// 统一请求封装：自动带 CSRF、401 回登录页、错误带 message
let csrfToken = null

async function fetchCsrfToken() {
  const res = await fetch('/api/auth/csrf', { credentials: 'include' })
  if (!res.ok) throw new Error('获取 CSRF token 失败')
  const data = await res.json()
  csrfToken = data.token
  return csrfToken
}

export async function api(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const headers = { ...(options.headers || {}) }

  if (!['GET', 'HEAD'].includes(method)) {
    headers['X-XSRF-TOKEN'] = csrfToken || await fetchCsrfToken()
  }
  if (options.body !== undefined && !headers['Content-Type']) {
    headers['Content-Type'] = 'application/json'
  }

  const res = await fetch(path, {
    credentials: 'include',
    ...options,
    method,
    headers,
    body: options.body !== undefined && typeof options.body !== 'string'
      ? JSON.stringify(options.body)
      : options.body,
  })

  if (res.status === 401 && !location.pathname.startsWith('/login')) {
    location.assign('/login')
    throw new Error('未登录')
  }
  if (res.status === 204) return null

  const text = await res.text()
  const data = text ? JSON.parse(text) : null
  if (!res.ok) throw new Error(data?.message || ('请求失败 (' + res.status + ')'))
  return data
}

export function resetCsrf() {
  csrfToken = null
}
