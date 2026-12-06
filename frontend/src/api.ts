import axios, { AxiosError } from 'axios';

const TOKEN_KEY = 'eip.token';

export const getToken = () => localStorage.getItem(TOKEN_KEY);
export const setToken = (t: string | null) =>
  t ? localStorage.setItem(TOKEN_KEY, t) : localStorage.removeItem(TOKEN_KEY);

/** core-policy-service, through the /api proxy (Vite in dev, nginx in Docker). */
export const core = axios.create({ baseURL: '/api' });
/** analytics-pricing-service, through the /pricing proxy. */
export const pricing = axios.create({ baseURL: '/pricing/api/v1' });

for (const client of [core, pricing]) {
  client.interceptors.request.use((config) => {
    const token = getToken();
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
  });
  client.interceptors.response.use(undefined, (error: AxiosError) => {
    if (error.response?.status === 401 && getToken()) {
      setToken(null);
      window.location.assign('/login');
    }
    return Promise.reject(error);
  });
}

/** A readable message from an API error (RFC 7807 detail, plain text, or a fallback). */
export function errorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as { detail?: string; title?: string } | string | undefined;
    if (typeof data === 'string' && data.trim() && !data.startsWith('<')) return data;
    if (data && typeof data === 'object' && (data.detail || data.title)) return (data.detail || data.title)!;
    if (!err.response) return 'Cannot reach the server. Is Docker running?';
    return `Request failed (${err.response.status})`;
  }
  return 'Something went wrong';
}
