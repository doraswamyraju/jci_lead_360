export async function apiLogin(email, password) {
  const res = await fetch('/api/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password })
  });
  return res.json();
}

export function saveSession(token, user) {
  localStorage.setItem('lead360_token', token);
  localStorage.setItem('lead360_user', JSON.stringify(user));
}

export function updateSessionUser(patch) {
  const session = getSession();
  if (!session) return null;
  const updated = { ...session.user, ...patch };
  localStorage.setItem('lead360_user', JSON.stringify(updated));
  return updated;
}

export function getSession() {
  const token = localStorage.getItem('lead360_token');
  const userStr = localStorage.getItem('lead360_user');
  if (!token || !userStr) return null;
  try {
    return { token, user: JSON.parse(userStr) };
  } catch (e) {
    return null;
  }
}

export function clearSession() {
  localStorage.removeItem('lead360_token');
  localStorage.removeItem('lead360_user');
}

export function getRememberedCredentials() {
  return {
    remember: localStorage.getItem('lead360_remember') !== 'false',
    email: localStorage.getItem('lead360_saved_email') || '',
    password: localStorage.getItem('lead360_saved_password') || ''
  };
}

export function saveRememberedCredentials(remember, email, password) {
  localStorage.setItem('lead360_remember', remember ? 'true' : 'false');
  if (remember) {
    localStorage.setItem('lead360_saved_email', email);
    localStorage.setItem('lead360_saved_password', password);
  } else {
    localStorage.removeItem('lead360_saved_email');
    localStorage.removeItem('lead360_saved_password');
  }
}

export function resolveAssetUrl(path) {
  if (!path) return '';
  if (path.startsWith('http://') || path.startsWith('https://') || path.startsWith('data:') || path.startsWith('blob:')) {
    return path;
  }
  return path.startsWith('/') ? path : `/${path}`;
}

export function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}
